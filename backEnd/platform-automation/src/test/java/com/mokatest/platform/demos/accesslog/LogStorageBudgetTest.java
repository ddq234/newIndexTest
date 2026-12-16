package com.mokatest.platform.demos.accesslog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class LogStorageBudgetTest {
    @TempDir Path directory;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);

    private RollingLogFiles writer(String kind) {
        return new RollingLogFiles(directory.resolve(kind), kind, 1024, clock);
    }

    private Path file(String kind, String name, int size, String modified) throws IOException {
        var dir = Files.createDirectories(directory.resolve(kind));
        var path = Files.write(dir.resolve(name), new byte[size]);
        return Files.setLastModifiedTime(path, FileTime.from(Instant.parse(modified)));
    }

    @Test
    void sharesOneLimitCountsOpenLogsAndDeletesOldestAcrossDirectories() throws IOException {
        var oldest = file("error", "error-2026-12-14.0.log.gz", 30, "2026-12-16T09:00:00Z");
        var next = file("access", "access-2026-12-15.10.log.gz", 45, "2026-12-15T10:00:00Z");
        var newer = file("error", "error-2026-12-15.0.log.gz", 15, "2026-12-15T11:00:00Z");
        var unrelated = file("access", "export.log", 1000, "2026-12-01T10:00:00Z");
        try (var access = writer("access"); var error = writer("error")) {
            var budget = new LogStorageBudget(100, 40, access, error);
            access.append(new byte[10]);
            budget.check();
            assertTrue(Files.exists(oldest), "Exactly the high watermark must not trigger cleanup");
            access.append(new byte[1]);
            budget.check();
            assertFalse(Files.exists(oldest));
            assertFalse(Files.exists(next));
            assertEquals(15, Files.size(newer));
            assertEquals(11, Files.size(directory.resolve("access/access-2026-12-16.0.log")));
            assertTrue(Files.exists(unrelated));
        }
    }

    @Test
    void neverDeletesAnOpenLogAndContinuesOnNextPassIfStillAboveLow() throws IOException {
        var archive = file("error", "error-2026-12-15.0.log.gz", 10, "2026-12-15T10:00:00Z");
        try (var access = writer("access"); var error = writer("error")) {
            var budget = new LogStorageBudget(30, 10, access, error);
            access.append(new byte[25]);
            error.append(new byte[3]);
            budget.check();
            assertFalse(Files.exists(archive));
            assertEquals(25, Files.size(directory.resolve("access/access-2026-12-16.0.log")));
            assertEquals(3, Files.size(directory.resolve("error/error-2026-12-16.0.log")));
            var lateArchive = file("error", "error-2026-12-15.1.log.gz", 1, "2026-12-15T11:00:00Z");
            budget.check();
            assertFalse(Files.exists(lateArchive), "Continue cleaning after the high watermark is no longer exceeded");
        }
    }

    @Test
    void countsClosedPlainLogsAsWellAsArchives() throws IOException {
        var plain = file("access", "access-2026-12-14.0.log", 40, "2026-12-14T10:00:00Z");
        var archive = file("error", "error-2026-12-15.0.log.gz", 25, "2026-12-15T10:00:00Z");
        try (var access = writer("access"); var error = writer("error")) {
            new LogStorageBudget(60, 25, access, error).check();
            assertFalse(Files.exists(plain));
            assertEquals(25, Files.size(archive), "Stop at exactly the low watermark");
        }
    }
}
