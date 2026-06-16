package com.example.documentsummary.processing.deadline;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProcessingDeadlineTest {

    @Test
    void positiveDurationCreatesDeadline() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

        ProcessingDeadline deadline = ProcessingDeadline.fromNow(clock, Duration.ofMinutes(20));

        assertThat(deadline.deadline()).isEqualTo(Instant.parse("2026-01-01T00:20:00Z"));
    }

    @Test
    void zeroDurationIsRejected() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

        assertThatThrownBy(() -> ProcessingDeadline.fromNow(clock, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxDuration must be positive");
    }

    @Test
    void negativeDurationIsRejected() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

        assertThatThrownBy(() -> ProcessingDeadline.fromNow(clock, Duration.ofMinutes(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxDuration must be positive");
    }

    @Test
    void notExpiredBeforeDeadline() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        ProcessingDeadline deadline = ProcessingDeadline.fromNow(clock, Duration.ofMinutes(1));

        deadline.checkNotExpired();
    }

    @Test
    void expiredExactlyAtDeadlineThrows() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        ProcessingDeadline deadline = ProcessingDeadline.fromNow(clock, Duration.ofMinutes(1));
        clock.setInstant(Instant.parse("2026-01-01T00:01:00Z"));

        assertThatThrownBy(deadline::checkNotExpired)
                .isInstanceOf(ProcessingTimeoutException.class)
                .hasMessage("Processing deadline exceeded");
    }

    @Test
    void afterDeadlineThrows() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        ProcessingDeadline deadline = ProcessingDeadline.fromNow(clock, Duration.ofMinutes(1));
        clock.setInstant(Instant.parse("2026-01-01T00:02:00Z"));

        assertThatThrownBy(deadline::checkNotExpired)
                .isInstanceOf(ProcessingTimeoutException.class)
                .hasMessage("Processing deadline exceeded");
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }

        void setInstant(Instant instant) {
            this.instant = instant;
        }
    }
}
