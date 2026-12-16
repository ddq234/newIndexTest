package com.mokatest.platform.demos.accesslog;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Only bounded, already sanitized records cross the thread boundary. */
@Component
public class RequestLogWriter {
    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZONE);
    private final ObjectMapper json = new ObjectMapper();
    private final RollingLogFiles access;
    private final RollingLogFiles error;
    private final LogStorageBudget budget;
    private final ArrayBlockingQueue<Record> queue = new ArrayBlockingQueue<>(1024);
    private final Thread worker = new Thread(this::drain, "request-log-writer");
    private final Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private final ErrorAppender errors = new ErrorAppender();
    private static final Record STOP = new Record(null, null);
    private record Record(RollingLogFiles files, byte[] bytes) {}
    private boolean stopped;

    RequestLogWriter(@Value("${mokatest.logs.directory:logs/backend}") Path base,
                     @Value("${mokatest.logs.total-high-watermark:4GB}") DataSize highWatermark,
                     @Value("${mokatest.logs.total-low-watermark:2GB}") DataSize lowWatermark) {
        Clock clock = Clock.system(ZONE);
        access = new RollingLogFiles(base.resolve("access"), "access", 100_000_000L, clock);
        error = new RollingLogFiles(base.resolve("error"), "error", 100_000_000L, clock);
        budget = new LogStorageBudget(highWatermark.toBytes(), lowWatermark.toBytes(), access, error);
    }

    @PostConstruct
    void start() {
        worker.setDaemon(true);
        worker.start();
        errors.setContext(root.getLoggerContext());
        errors.start();
        root.addAppender(errors);
    }

    void access(Map<String, Object> fields) {
        try {
            String line = json.writeValueAsString(fields) + "\n";
            if (line.getBytes(StandardCharsets.UTF_8).length > 2048) {
                fields.put("params", Map.of("truncated", true));
                line = json.writeValueAsString(fields) + "\n";
            }
            if (line.getBytes(StandardCharsets.UTF_8).length > 2048) {
                line = json.writeValueAsString(Map.of("traceId", fields.get("traceId"), "time", fields.get("time"), "truncated", true)) + "\n";
            }
            submit(new Record(access, line.getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException e) {
            System.err.println("Unable to encode request log");
        }
    }

    // Never persist arbitrary formatted messages, SQL, exception arguments or response bodies.
    private final class ErrorAppender extends UnsynchronizedAppenderBase<ILoggingEvent> {
        @Override protected void append(ILoggingEvent event) {
            if (!event.getLevel().isGreaterOrEqual(Level.ERROR)) return;
            String trace = event.getMDCPropertyMap().getOrDefault("traceId", "-");
            StringBuilder text = new StringBuilder(TIME.format(Instant.ofEpochMilli(event.getTimeStamp())))
                    .append(" ERROR [").append(trace).append("] ").append(event.getLoggerName()).append('\n');
            IThrowableProxy cause = event.getThrowableProxy();
            for (int i = 0; cause != null && i < 8; i++, cause = cause.getCause()) {
                if (i > 0) text.append("Caused by: ");
                text.append(cause.getClassName()).append('\n');
                for (var frame : cause.getStackTraceElementProxyArray()) {
                    if (text.length() > 30000) break;
                    text.append("\tat ").append(frame.getStackTraceElement()).append('\n');
                }
            }
            byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 32768) {
                int end = 32750;
                while ((bytes[end] & 0xc0) == 0x80) end--;
                bytes = (new String(bytes, 0, end, StandardCharsets.UTF_8) + "...[truncated]\n").getBytes(StandardCharsets.UTF_8);
            }
            submit(new Record(error, bytes));
        }
    }

    // Backpressure instead of silently discarding INFO events when the queue fills.
    private synchronized void submit(Record record) {
        if (stopped) return;
        boolean interrupted = false;
        while (true) {
            try { queue.put(record); break; }
            catch (InterruptedException e) { interrupted = true; }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    private void drain() {
        long nextCheck = 0;
        long nextBudgetCheck = 0;
        while (true) {
            long now = System.currentTimeMillis();
            if (now >= nextCheck) {
                for (var files : new RollingLogFiles[]{access, error}) {
                    try { files.maintain(); } catch (IOException | RuntimeException e) { failure(e); }
                }
                nextCheck = Math.min(now + 3600_000, Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate()
                        .plusDays(1).atStartOfDay(ZONE).toInstant().toEpochMilli());
            }
            if (now >= nextBudgetCheck) {
                try { budget.check(); } catch (IOException | RuntimeException e) { failure(e); }
                nextBudgetCheck = System.currentTimeMillis() + 10_000;
            }
            try {
                Record record = queue.poll(Math.min(nextCheck, nextBudgetCheck) - System.currentTimeMillis(),
                        TimeUnit.MILLISECONDS);
                if (record == STOP) break;
                if (record != null) record.files.append(record.bytes);
            } catch (InterruptedException ignored) {
                // Shutdown uses an ordered poison pill so queued requests are flushed first.
            } catch (IOException | RuntimeException e) { failure(e); }
        }
        for (var files : new RollingLogFiles[]{access, error}) {
            try { files.close(); } catch (IOException e) { failure(e); }
        }
    }

    private long lastWarning;
    private void failure(Exception e) {
        long now = System.currentTimeMillis();
        if (now - lastWarning > 60_000) {
            System.err.println("Request log I/O failed; check disk space and permissions: " + e.getClass().getSimpleName());
            lastWarning = now;
        }
    }

    @PreDestroy
    void shutdown() throws InterruptedException {
        root.detachAppender(errors);
        errors.stop();
        synchronized (this) {
            submit(STOP);
            stopped = true;
        }
        worker.join(10000);
    }
}
