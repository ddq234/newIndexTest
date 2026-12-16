package com.mokatest.platform.demos.accesslog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.zip.GZIPInputStream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class RollingLogFilesTest {
    @TempDir Path directory;
    private final TestClock clock = new TestClock();

    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-16T15:59:59Z");
        @Override public ZoneId getZone() { return ZoneId.of("Asia/Shanghai"); }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }

    private RollingLogFiles logs(long limit) {
        return new RollingLogFiles(directory, "access", limit, clock);
    }

    private Path file(String suffix) {
        return directory.resolve("access-2026-12-" + suffix);
    }

    private String unzip(String suffix) throws IOException {
        try (var input = new GZIPInputStream(Files.newInputStream(file(suffix)))) {
            return new String(input.readAllBytes(), UTF_8);
        }
    }

    @Test
    void rollsBeforeOverflowWithoutSplittingUtf8AndArchivesAtExactLimit() throws IOException {
        try (var writer = logs(6)) {
            writer.append("甲\n".getBytes(UTF_8));
            assertThrows(IOException.class, () -> writer.append("甲乙\n".getBytes(UTF_8)));
            writer.append("乙\n".getBytes(UTF_8));
            assertEquals("甲\n", unzip("16.0.log.gz"));
            assertFalse(Files.exists(file("16.0.log")));
            writer.append("c\n".getBytes(UTF_8));
            assertEquals("乙\nc\n", unzip("16.1.log.gz"));
            assertFalse(Files.exists(file("16.2.log")));
        }
    }

    @Test
    void archiveRestoresReadMaskOnlyWhenSourceAllowsIt() throws IOException {
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.getFileStore(directory).supportsFileAttributeView("posix"));
        for (String mode : new String[]{"rw-r-----", "rw-------"}) {
            String suffix = mode.equals("rw-r-----") ? "15.0.log" : "15.1.log";
            var permissions = java.nio.file.attribute.PosixFilePermissions.fromString(mode);
            Files.setPosixFilePermissions(Files.writeString(file(suffix), "test"), permissions);
            try (var writer = logs(100)) {
                writer.maintain();
            }
            assertEquals(permissions, Files.getPosixFilePermissions(file(suffix + ".gz")));
            assertEquals("test", unzip(suffix + ".gz"));
        }
    }

    @Test
    void restartsAppendToLatestPartialOrAdvanceAfterArchive() throws IOException {
        try (var first = logs(4)) {
            first.append("a\n".getBytes(UTF_8));
        }
        try (var second = logs(4)) {
            second.maintain();
            second.append("b\n".getBytes(UTF_8));
        }
        try (var third = logs(4)) {
            third.append("c\n".getBytes(UTF_8));
        }
        assertEquals("a\nb\n", unzip("16.0.log.gz"));
        assertEquals("c\n", Files.readString(file("16.1.log")));
    }

    @Test
    void maintenanceAndAppendUseLocalMidnightEvenWithoutTraffic() throws IOException {
        try (var writer = logs(100)) {
            writer.append("a\n".getBytes(UTF_8));
            clock.now = clock.now.plusSeconds(1);
            writer.maintain();
            assertEquals("a\n", unzip("16.0.log.gz"));
            assertFalse(Files.exists(file("17.0.log")));
            writer.append("b\n".getBytes(UTF_8));
            clock.now = clock.now.plusSeconds(86400);
            writer.append("c\n".getBytes(UTF_8));
            assertEquals("b\n", unzip("17.0.log.gz"));
            assertEquals("c\n", Files.readString(file("18.0.log")));
        }
    }

    @Test
    void keepsFifteenCalendarDatesAndNeverTouchesUnrelatedFiles() throws IOException {
        Files.writeString(file("01.0.log.gz"), "expired");
        Files.writeString(file("01.1.log"), "expired");
        Files.writeString(file("02.0.log"), "oldest\n");
        Path[] unrelated = { directory.resolve("error-2026-12-01.0.log.gz"), file("01.0.log.bak"),
                directory.resolve("access-2026-02-30.0.log"), file("01.01.log"), file("01.1.log.gz.tmp") };
        for (Path path : unrelated) Files.writeString(path, "keep");
        Files.createDirectory(file("01.2.log"));
        try (var writer = logs(100)) {
            writer.maintain();
            assertFalse(Files.exists(file("01.0.log.gz")));
            assertFalse(Files.exists(file("01.1.log")));
            assertEquals("oldest\n", unzip("02.0.log.gz"));
            clock.now = clock.now.plusSeconds(1);
            writer.maintain();
            assertFalse(Files.exists(file("02.0.log.gz")));
            for (Path path : unrelated) assertEquals("keep", Files.readString(path));
            assertTrue(Files.isDirectory(file("01.2.log")));
        }
    }

    @Test
    void rejectsUnsafePrefixAndDoesNotReopenAfterClose() throws IOException {
        assertThrows(IllegalArgumentException.class,
                () -> new RollingLogFiles(directory, "../other", 100, clock));
        var writer = logs(100);
        writer.close();
        assertThrows(IOException.class, writer::maintain);
        assertThrows(IOException.class, () -> writer.append("x\n".getBytes(UTF_8)));
        assertFalse(Files.exists(file("16.0.log")));
    }

    @Test
    void collisionNeverOverwritesEitherCopy() throws IOException {
        Files.writeString(file("16.0.log.gz"), "archived");
        Files.writeString(file("16.0.log"), "original");
        try (var writer = logs(100)) {
            writer.append("new\n".getBytes(UTF_8));
        }
        assertEquals("archived", Files.readString(file("16.0.log.gz")));
        assertEquals("original", Files.readString(file("16.0.log")));
        assertEquals("new\n", Files.readString(file("16.1.log")));
    }

    @Test
    @org.junit.jupiter.api.condition.DisabledOnOs(org.junit.jupiter.api.condition.OS.WINDOWS)
    void skipsSymlinksForCleanupAndRestart() throws IOException {
        Path other = Files.writeString(directory.resolve("other"), "keep");
        Files.createSymbolicLink(file("01.0.log.gz"), other);
        Files.createSymbolicLink(file("16.0.log"), other);
        try (var writer = logs(100)) {
            writer.append("new\n".getBytes(UTF_8));
        }
        assertEquals("keep", Files.readString(other));
        assertTrue(Files.isSymbolicLink(file("01.0.log.gz")));
        assertEquals("new\n", Files.readString(file("16.1.log")));
    }
}
