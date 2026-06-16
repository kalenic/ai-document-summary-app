package com.example.documentsummary.processing.deadline;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public final class ProcessingDeadline {

    private final Clock clock;
    private final Instant deadline;

    private ProcessingDeadline(Clock clock, Instant deadline) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.deadline = Objects.requireNonNull(deadline, "deadline must not be null");
    }

    public static ProcessingDeadline fromNow(Clock clock, Duration maxDuration) {
        Objects.requireNonNull(clock, "clock must not be null");
        Objects.requireNonNull(maxDuration, "maxDuration must not be null");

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
