package com.mokatest.platform.demos.accesslog;

import com.google.common.net.InetAddresses;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Request-owned state: never retain a Servlet request, a response body, or a Throwable. */
final class AccessEvent {
    static final String KEY = AccessEvent.class.getName();
    final String traceId = UUID.randomUUID().toString().replace("-", "");
    final Map<String,Object> fields = new LinkedHashMap<>();
    final SafeParams params = new SafeParams();
    private final long started = System.nanoTime();
    private final AtomicBoolean done = new AtomicBoolean();
    private final boolean health;
    Integer team, project, code;
    volatile String failure;
    volatile boolean serverError;

    static AccessEvent get(HttpServletRequest request) { return (AccessEvent) request.getAttribute(KEY); }

    AccessEvent(HttpServletRequest request, boolean trustProxy) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        health = path.equals("/actuator/health");
        String ip = request.getRemoteAddr();
        String real = request.getHeader("X-Real-IP");
        if (trustProxy && real != null && real.length() <= 45 && InetAddresses.isInetAddress(real)) ip = real;
        fields.put("time", RequestLogWriter.TIME.format(Instant.now()));
        fields.put("traceId", traceId);
        fields.put("ip", ip);
        fields.put("username", "anonymous");
        fields.put("method", request.getMethod());
        boolean ws = path.equals("/ws/debug") || path.equals("/ws/apiSceneDebug");
        fields.put("uri", health || ws ? request.getRequestURI() : request.getContextPath() + "/**");
        fields.put("apiName", ws ? "WebSocket握手" : health ? "健康检查" : "未匹配路由");
        if (request.getContentLengthLong() > 0) fields.put("requestSize", request.getContentLengthLong());
    }

    void finish(HttpServletResponse response, RequestLogWriter writer, long slowMs) {
        if (!done.compareAndSet(false, true)) return;
        int status = response.getStatus();
        if (health && status < 400 && failure == null && (code == null || code == 200)) return;
        long duration = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        Map<String,Object> summary = params.result();
        Object teamId = team != null ? team : summary.get("teamId");
        Object projectId = project != null ? project : summary.get("projectId");
        if (teamId != null) fields.put("teamId", teamId);
        if (projectId != null) fields.put("projectId", projectId);
        fields.put("params", summary);
        fields.put("httpStatus", status);
        if (code != null) fields.put("code", code);
        fields.put("costMs", duration);
        if (failure != null) fields.put("exception", failure);
        if (duration >= slowMs) fields.put("slow", true);
        boolean warn = status >= 400 || (code != null && code != 200) || failure != null || duration >= slowMs;
        fields.put("level", serverError || status >= 500 ? "ERROR" : warn ? "WARN" : "INFO");
        writer.access(fields);
    }

    static void withTrace(String id, Runnable action) {
        String previous = MDC.get("traceId");
        MDC.put("traceId", id);
        try { action.run(); }
        finally { if (previous == null) MDC.remove("traceId"); else MDC.put("traceId", previous); }
    }
}
