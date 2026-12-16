package com.mokatest.platform.demos.accesslog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shared high/low watermarks. Called only by the logging worker. */
final class LogStorageBudget {
    private record Candidate(RollingLogFiles owner, RollingLogFiles.StoredLog log) {}

    private static final Comparator<Candidate> OLDEST_FIRST = Comparator
            .comparing((Candidate entry) -> entry.log().date())
            .thenComparing(entry -> entry.log().modified())
            .thenComparingLong(entry -> entry.log().index())
            .thenComparing(entry -> entry.log().path());

    private final long high;
    private final long low;
    private final List<RollingLogFiles> writers;
    private boolean cleaning;

    LogStorageBudget(long high, long low, RollingLogFiles... writers) {
        if (low < 0 || high <= low) throw new IllegalArgumentException("Invalid log storage watermarks");
        this.high = high;
        this.low = low;
        this.writers = List.of(writers);
    }

    void check() throws IOException {
        long total = 0;
        List<Candidate> inactive = new ArrayList<>();
        for (RollingLogFiles writer : writers) {
            for (RollingLogFiles.StoredLog log : writer.storedLogs()) {
                total += log.bytes();
                if (!log.active()) inactive.add(new Candidate(writer, log));
            }
        }
        if (!cleaning && total <= high) return;
        cleaning = true;
        inactive.sort(OLDEST_FIRST);
        for (Candidate candidate : inactive) {
            if (total <= low) break;
            if (candidate.owner().deleteInactive(candidate.log())) total -= candidate.log().bytes();
        }
        // If a previous pass was interrupted, keep cleaning down to the low watermark.
        cleaning = total > low;
    }
}
