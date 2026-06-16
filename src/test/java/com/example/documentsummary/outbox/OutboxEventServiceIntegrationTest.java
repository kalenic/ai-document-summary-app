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

        int deleted = outboxEventRepository.deleteOldPublishedEvents(
                TestClockConfig.FIXED_INSTANT.plusSeconds(1),
                10
        );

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

        int deleted = outboxEventRepository.deleteOldFailedEvents(
                TestClockConfig.FIXED_INSTANT.plusSeconds(1),
                10
        );

        assertThat(deleted).isEqualTo(1);
        assertThat(outboxEventRepository.findById(failedEventId)).isEmpty();
    }
}
