package com.example.documentsummary.outbox.summary;

import com.example.documentsummary.outbox.OutboxEventService;
import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class OutboxSummaryJobEventRecorder implements SummaryJobEventRecorder {

    private final OutboxEventService outboxEventService;
    private final ObjectMapper objectMapper;

    public OutboxSummaryJobEventRecorder(
            OutboxEventService outboxEventService,
            ObjectMapper objectMapper
    ) {
        this.outboxEventService = outboxEventService;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void recordProcessingRequested(UUID jobId, Instant nextAttemptAt) {
        String payloadJson = toPayloadJson(jobId);
        outboxEventService.recordPendingEvent(
                AggregateType.SUMMARY_JOB,
                jobId,
                OutboxEventType.SUMMARY_JOB_PROCESSING_REQUESTED,
                payloadJson,
                nextAttemptAt
        );
    }

    private String toPayloadJson(UUID jobId) {
        try {
            return objectMapper.writeValueAsString(Map.of("jobId", jobId.toString()));
        } catch (JsonProcessingException e) {
            // Should never happen; treat as internal error for dev convenience.
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}

