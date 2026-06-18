package com.example.documentsummary.outbox;

import com.example.documentsummary.config.OutboxProperties;
import com.example.documentsummary.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultOutboxEventServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private final Clock clock = Clock.fixed(TestClockConfig.FIXED_INSTANT, ZoneOffset.UTC);

    private DefaultOutboxEventService service;

    @BeforeEach
    void setUp() {
        service = new DefaultOutboxEventService(outboxEventRepository, outboxProperties(), clock);
    }

    @Test
    void recoverStalePublishingEventsResetsExpiredPublishingEventsToPending() {
        UUID eventId = UUID.randomUUID();
        when(outboxEventRepository.markExhaustedStalePublishingEventsFailed(
                TestClockConfig.FIXED_INSTANT,
                "Outbox publishing lock expired after max publish attempts",
                100
        )).thenReturn(0);
        when(outboxEventRepository.findStalePublishingEvents(TestClockConfig.FIXED_INSTANT, 100))
                .thenReturn(List.of(eventId));
        when(outboxEventRepository.resetStalePublishingToPending(
                eventId,
                TestClockConfig.FIXED_INSTANT,
                TestClockConfig.FIXED_INSTANT
        )).thenReturn(1);

        int recovered = service.recoverStalePublishingEvents();

        assertThat(recovered).isEqualTo(1);
        verify(outboxEventRepository).resetStalePublishingToPending(
                eventId,
                TestClockConfig.FIXED_INSTANT,
                TestClockConfig.FIXED_INSTANT
        );
    }

    @Test
    void recoverStalePublishingEventsMarksExhaustedStaleEventsFailedBeforeResettingRetryableEvents() {
        UUID eventId = UUID.randomUUID();
        when(outboxEventRepository.markExhaustedStalePublishingEventsFailed(
                TestClockConfig.FIXED_INSTANT,
                "Outbox publishing lock expired after max publish attempts",
                100
        )).thenReturn(2);
        when(outboxEventRepository.findStalePublishingEvents(TestClockConfig.FIXED_INSTANT, 98))
                .thenReturn(List.of(eventId));
        when(outboxEventRepository.resetStalePublishingToPending(
                eventId,
                TestClockConfig.FIXED_INSTANT,
                TestClockConfig.FIXED_INSTANT
        )).thenReturn(1);

        int recovered = service.recoverStalePublishingEvents();

        assertThat(recovered).isEqualTo(3);
        verify(outboxEventRepository).markExhaustedStalePublishingEventsFailed(
                TestClockConfig.FIXED_INSTANT,
                "Outbox publishing lock expired after max publish attempts",
                100
        );
        verify(outboxEventRepository).findStalePublishingEvents(TestClockConfig.FIXED_INSTANT, 98);
    }

    @Test
    void cleanupOldTerminalEventsPassesRetentionAndBatchSizeToRepository() {
        Instant now = TestClockConfig.FIXED_INSTANT;
        when(outboxEventRepository.deleteOldPublishedEvents(
                eq(now.minus(Duration.ofHours(72))),
                eq(500)
        )).thenReturn(2);
        when(outboxEventRepository.deleteOldFailedEvents(
                eq(now.minus(Duration.ofDays(7))),
                eq(500)
        )).thenReturn(1);

        int deleted = service.cleanupOldTerminalEvents();

        assertThat(deleted).isEqualTo(3);

        ArgumentCaptor<Instant> publishedBeforeCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(outboxEventRepository).deleteOldPublishedEvents(publishedBeforeCaptor.capture(), eq(500));
        assertThat(publishedBeforeCaptor.getValue()).isEqualTo(now.minus(Duration.ofHours(72)));

        ArgumentCaptor<Instant> failedBeforeCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(outboxEventRepository).deleteOldFailedEvents(failedBeforeCaptor.capture(), eq(500));
        assertThat(failedBeforeCaptor.getValue()).isEqualTo(now.minus(Duration.ofDays(7)));
    }

    private static OutboxProperties outboxProperties() {
        return new OutboxProperties(
                new OutboxProperties.Publisher(true, 10, Duration.ofSeconds(1), Duration.ofMinutes(2), 5),
                new OutboxProperties.StalePublishingRecovery(true, Duration.ofMinutes(1), 100),
                new OutboxProperties.Cleanup(
                        true,
                        Duration.ofMinutes(10),
                        Duration.ofHours(72),
                        Duration.ofDays(7),
                        500
                )
        );
    }
}
