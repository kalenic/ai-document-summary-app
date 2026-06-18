package com.example.documentsummary.processing.deadline;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

public final class ProcessingDeadline {

    private final Clock clock;
    private final Instant deadline;

    private ProcessingDeadline(Clock clock, Instant deadline) {
        this.clock = clock;
        this.deadline = deadline;
    }

    public static ProcessingDeadline fromNow(Clock clock, Duration maxDuration) {
        if (maxDuration.isZero() || maxDuration.isNegative()) {
            throw new IllegalArgumentException("maxDuration must be positive");
        }

        return new ProcessingDeadline(clock, clock.instant().plus(maxDuration));
    }

    public void checkNotExpired() {
        if (!clock.instant().isBefore(deadline)) {
            throw new ProcessingTimeoutException("Processing deadline exceeded");
        }
    }

    public Instant deadline() {
        return deadline;
    }
}
