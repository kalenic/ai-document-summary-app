package com.example.documentsummary.outbox;

import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventType;
import com.example.documentsummary.outbox.view.OutboxEventToPublish;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventService {

    void recordPendingEvent(
            AggregateType aggregateType,
            UUID aggregateId,
            OutboxEventType eventType,
            String payloadJson,
            Instant nextAttemptAt
    );

    List<OutboxEventToPublish> claimDuePendingEvents(String publisherOwner, int batchSize);

    void markPublished(UUID eventId, String publisherOwner);

    void markPendingForRetry(UUID eventId, String publisherOwner, Instant nextAttemptAt, String error);

    void markPublishFailed(UUID eventId, String publisherOwner, String error);

    int recoverStalePublishingEvents();

    int cleanupOldTerminalEvents();
}
