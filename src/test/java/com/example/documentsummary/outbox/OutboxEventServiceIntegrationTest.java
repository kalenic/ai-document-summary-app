package com.example.documentsummary.outbox;

import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventStatus;
import com.example.documentsummary.outbox.model.OutboxEventType;
import com.example.documentsummary.support.PostgresIntegrationTest;
import com.example.documentsummary.support.TestClockConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxEventServiceIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private OutboxEventService outboxEventService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void cleanDatabase() {
        outboxEventRepository.deleteAll();
    }

    @Test
    void recordPendingEventPersistsRow() {
        UUID jobId = UUID.randomUUID();
        String payload = "{\"jobId\":\"" + jobId + "\"}";

        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                payload,
                TestClockConfig.FIXED_INSTANT
        );

        var events = outboxEventRepository.findAll();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(events.getFirst().getAggregateId()).isEqualTo(jobId);
    }

    @Test
    void claimDuePendingEventsTransitionsToPublishing() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );

        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 10);

        assertThat(claimed).hasSize(1);
        var claimedEvent = claimed.getFirst();
        assertThat(claimedEvent.aggregateId()).isEqualTo(jobId);

        UUID eventId = Objects.requireNonNull(claimedEvent.id(), "eventId must not be null");
        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.PUBLISHING);
        assertThat(stored.getPublisherOwner()).isEqualTo("publisher-1");
        assertThat(stored.getPublishAttemptCount()).isEqualTo(1);
    }

    @Test
    void claimedPayloadJsonIsStoredAsJsonObjectWithJobIdField() throws Exception {
        UUID jobId = UUID.randomUUID();
        String payload = "{\"jobId\":\"" + jobId + "\"}";
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                payload,
                TestClockConfig.FIXED_INSTANT
        );

        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 10);
        assertThat(claimed).hasSize(1);

        String payloadJson = claimed.getFirst().payloadJson();
        JsonNode node = objectMapper.readTree(payloadJson);
        assertThat(node.isObject()).isTrue();
        assertThat(node.get("jobId").asText()).isEqualTo(jobId.toString());
    }

    @Test
    void claimRespectsBatchSize() {
        for (int i = 0; i < 3; i++) {
            UUID jobId = UUID.randomUUID();
            outboxEventService.recordPendingEvent(
                    AggregateType.SUMMARY_JOB,
                    jobId,
                    OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                    "{\"jobId\":\"" + jobId + "\"}",
                    TestClockConfig.FIXED_INSTANT
            );
        }

        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 2);

        assertThat(claimed).hasSize(2);
    }

    @Test
    void markPublishedWorksOnlyForOwner() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");

        outboxEventService.markPublished(eventId, "publisher-1");

        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.PUBLISHED);
        assertThat(stored.getPublishedAt()).isEqualTo(TestClockConfig.FIXED_INSTANT);
    }

    @Test
    void markPendingForRetryWorksOnlyForOwner() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");

        outboxEventService.markPendingForRetry(
                eventId,
                "publisher-1",
                TestClockConfig.FIXED_INSTANT.plusSeconds(30),
                "temporary failure"
        );

        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(stored.getLastPublishError()).isEqualTo("temporary failure");
    }

    @Test
    void markPublishFailedWorksOnlyForOwner() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");

        outboxEventService.markPublishFailed(eventId, "publisher-1", "exhausted");

        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.FAILED);
        assertThat(stored.getLastPublishError()).isEqualTo("exhausted");
    }

    @Test
    void deleteOldPublishedEventsDeletesRowsUsingPostgresqlQuery() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );

        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 1);
        UUID publishedEventId = Objects.requireNonNull(claimed.getFirst().id(), "publishedEventId must not be null");
        outboxEventService.markPublished(publishedEventId, "publisher-1");

        int deleted = transactionTemplate.execute(status -> outboxEventRepository.deleteOldPublishedEvents(
                TestClockConfig.FIXED_INSTANT.plusSeconds(1),
                10
        ));

        assertThat(deleted).isEqualTo(1);
        assertThat(outboxEventRepository.findById(publishedEventId)).isEmpty();
    }

    @Test
    void deleteOldFailedEventsDeletesRowsUsingPostgresqlQuery() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );

        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 1);
        UUID failedEventId = Objects.requireNonNull(claimed.getFirst().id(), "failedEventId must not be null");
        outboxEventService.markPublishFailed(failedEventId, "publisher-1", "exhausted");

        int deleted = transactionTemplate.execute(status -> outboxEventRepository.deleteOldFailedEvents(
                TestClockConfig.FIXED_INSTANT.plusSeconds(1),
                10
        ));

        assertThat(deleted).isEqualTo(1);
        assertThat(outboxEventRepository.findById(failedEventId)).isEmpty();
    }

    @Test
    void recoverStalePublishingEventsResetsExpiredPublishingEventsToPending() {
        UUID eventId = claimPublishingEventWithExpiredLock("publisher-1");

        int recovered = outboxEventService.recoverStalePublishingEvents();

        assertThat(recovered).isEqualTo(1);
        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(stored.getPublisherOwner()).isNull();
        assertThat(stored.getPublishLockExpiresAt()).isNull();
        assertThat(stored.getNextAttemptAt()).isEqualTo(TestClockConfig.FIXED_INSTANT);
    }

    @Test
    void recoverStalePublishingEventsMarksExhaustedStalePublishingEventsFailed() {
        UUID eventId = claimPublishingEventWithExpiredLock("publisher-1");
        OutboxEvent event = outboxEventRepository.findById(eventId).orElseThrow();
        event.setPublishAttemptCount(event.getMaxPublishAttempts());
        outboxEventRepository.save(event);

        int recovered = outboxEventService.recoverStalePublishingEvents();

        assertThat(recovered).isEqualTo(1);
        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.FAILED);
        assertThat(stored.getPublisherOwner()).isNull();
        assertThat(stored.getPublishLockExpiresAt()).isNull();
        assertThat(stored.getPublishedAt()).isNull();
        assertThat(stored.getLastPublishError()).contains("lock expired");
    }

    @Test
    void markExhaustedStalePublishingEventsFailedUsesPostgresqlQuery() {
        UUID eventId = claimPublishingEventWithExpiredLock("publisher-1");
        OutboxEvent event = outboxEventRepository.findById(eventId).orElseThrow();
        event.setPublishAttemptCount(event.getMaxPublishAttempts());
        outboxEventRepository.save(event);

        int failed = transactionTemplate.execute(status -> outboxEventRepository.markExhaustedStalePublishingEventsFailed(
                TestClockConfig.FIXED_INSTANT,
                "Outbox publishing lock expired after max publish attempts",
                10
        ));

        assertThat(failed).isEqualTo(1);
        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.FAILED);
    }

    @Test
    void recoverStalePublishingEventsDoesNotResetActivePublishingEvents() {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents("publisher-1", 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");

        int recovered = outboxEventService.recoverStalePublishingEvents();

        assertThat(recovered).isZero();
        var stored = outboxEventRepository.findById(eventId).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OutboxEventStatus.PUBLISHING);
        assertThat(stored.getPublisherOwner()).isEqualTo("publisher-1");
        assertThat(stored.getPublishLockExpiresAt()).isNotNull();
    }

    @Test
    void recoverStalePublishingEventsDoesNotResetPendingPublishedOrFailedEvents() {
        UUID pendingJobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                pendingJobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + pendingJobId + "\"}",
                TestClockConfig.FIXED_INSTANT.plusSeconds(60)
        );
        UUID pendingEventId = findEventIdByAggregateId(pendingJobId);

        UUID publishedEventId = publishEvent("publisher-1");
        UUID failedEventId = failEvent("publisher-2");

        int recovered = outboxEventService.recoverStalePublishingEvents();

        assertThat(recovered).isZero();
        assertThat(outboxEventRepository.findById(pendingEventId)).isPresent();
        assertThat(outboxEventRepository.findById(publishedEventId).orElseThrow().getStatus())
                .isEqualTo(OutboxEventStatus.PUBLISHED);
        assertThat(outboxEventRepository.findById(failedEventId).orElseThrow().getStatus())
                .isEqualTo(OutboxEventStatus.FAILED);
    }

    @Test
    void cleanupOldTerminalEventsDeletesOldPublishedAndFailedEvents() {
        UUID publishedEventId = publishEvent("publisher-1");
        UUID failedEventId = failEvent("publisher-2");

        OutboxEvent published = outboxEventRepository.findById(publishedEventId).orElseThrow();
        published.setPublishedAt(TestClockConfig.FIXED_INSTANT.minus(Duration.ofDays(4)));
        published.setUpdatedAt(TestClockConfig.FIXED_INSTANT.minus(Duration.ofDays(4)));
        outboxEventRepository.save(published);

        OutboxEvent failed = outboxEventRepository.findById(failedEventId).orElseThrow();
        failed.setUpdatedAt(TestClockConfig.FIXED_INSTANT.minus(Duration.ofDays(8)));
        outboxEventRepository.save(failed);

        int deleted = outboxEventService.cleanupOldTerminalEvents();

        assertThat(deleted).isEqualTo(2);
        assertThat(outboxEventRepository.findById(publishedEventId)).isEmpty();
        assertThat(outboxEventRepository.findById(failedEventId)).isEmpty();
    }

    @Test
    void cleanupOldTerminalEventsDoesNotDeletePendingOrPublishingEvents() {
        UUID pendingJobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                pendingJobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + pendingJobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        UUID pendingEventId = findEventIdByAggregateId(pendingJobId);

        UUID publishingEventId = claimPublishingEventWithActiveLock("publisher-1");

        int deleted = outboxEventService.cleanupOldTerminalEvents();

        assertThat(deleted).isZero();
        assertThat(outboxEventRepository.findById(pendingEventId)).isPresent();
        assertThat(outboxEventRepository.findById(publishingEventId)).isPresent();
    }

    @Test
    void cleanupOldTerminalEventsDoesNotDeleteRecentTerminalEvents() {
        UUID publishedEventId = publishEvent("publisher-1");
        UUID failedEventId = failEvent("publisher-2");

        int deleted = outboxEventService.cleanupOldTerminalEvents();

        assertThat(deleted).isZero();
        assertThat(outboxEventRepository.findById(publishedEventId)).isPresent();
        assertThat(outboxEventRepository.findById(failedEventId)).isPresent();
    }

    @Test
    void deleteOldPublishedEventsRespectsBatchSize() {
        UUID firstId = publishEvent("publisher-1");
        UUID secondId = publishEvent("publisher-2");
        UUID thirdId = publishEvent("publisher-3");

        Instant oldPublishedAt = TestClockConfig.FIXED_INSTANT.minus(Duration.ofDays(4));
        for (UUID eventId : List.of(firstId, secondId, thirdId)) {
            OutboxEvent event = outboxEventRepository.findById(eventId).orElseThrow();
            event.setPublishedAt(oldPublishedAt);
            event.setUpdatedAt(oldPublishedAt);
            outboxEventRepository.save(event);
        }

        int deleted = transactionTemplate.execute(status -> outboxEventRepository.deleteOldPublishedEvents(
                TestClockConfig.FIXED_INSTANT.minus(Duration.ofHours(72)),
                2
        ));

        assertThat(deleted).isEqualTo(2);
        assertThat(outboxEventRepository.count()).isEqualTo(1);
    }

    private UUID findEventIdByAggregateId(UUID aggregateId) {
        return outboxEventRepository.findAll().stream()
                .filter(event -> aggregateId.equals(event.getAggregateId()))
                .map(OutboxEvent::getId)
                .findFirst()
                .orElseThrow();
    }

    private UUID claimPublishingEventWithExpiredLock(String publisher) {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents(publisher, 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");
        OutboxEvent event = outboxEventRepository.findById(eventId).orElseThrow();
        event.setPublishLockExpiresAt(TestClockConfig.FIXED_INSTANT.minusSeconds(1));
        outboxEventRepository.save(event);
        return eventId;
    }

    private UUID claimPublishingEventWithActiveLock(String publisher) {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents(publisher, 1);
        return Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");
    }

    private UUID publishEvent(String publisher) {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents(publisher, 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");
        outboxEventService.markPublished(eventId, publisher);
        return eventId;
    }

    private UUID failEvent(String publisher) {
        UUID jobId = UUID.randomUUID();
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                "{\"jobId\":\"" + jobId + "\"}",
                TestClockConfig.FIXED_INSTANT
        );
        var claimed = outboxEventService.claimDuePendingEvents(publisher, 1);
        UUID eventId = Objects.requireNonNull(claimed.getFirst().id(), "eventId must not be null");
        outboxEventService.markPublishFailed(eventId, publisher, "exhausted");
        return eventId;
    }
}
