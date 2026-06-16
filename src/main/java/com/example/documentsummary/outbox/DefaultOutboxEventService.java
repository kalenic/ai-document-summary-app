package com.example.documentsummary.outbox;

import com.example.documentsummary.config.OutboxProperties;
import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventStatus;
import com.example.documentsummary.outbox.model.OutboxEventType;
import com.example.documentsummary.outbox.view.OutboxEventToPublish;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DefaultOutboxEventService implements OutboxEventService {

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxProperties outboxProperties;
    private final Clock clock;

    public DefaultOutboxEventService(
            OutboxEventRepository outboxEventRepository,
            OutboxProperties outboxProperties,
            Clock clock
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxProperties = outboxProperties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void recordPendingEvent(
            AggregateType aggregateType,
            UUID aggregateId,
            OutboxEventType eventType,
            String payloadJson,
            Instant nextAttemptAt
    ) {
        Instant now = clock.instant();

        var event = new OutboxEvent();
        event.setId(UUID.randomUUID());
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setPayload(payloadJson);

        event.setStatus(OutboxEventStatus.PENDING);
        event.setPublisherOwner(null);
        event.setPublishLockExpiresAt(null);
        event.setPublishedAt(null);

        event.setCreatedAt(now);
        event.setUpdatedAt(now);

        event.setPublishAttemptCount(0);
        event.setMaxPublishAttempts(outboxProperties.publisher().maxPublishAttempts());
        event.setNextAttemptAt(nextAttemptAt);
        event.setLastPublishError(null);

        event.setVersion(0);

        outboxEventRepository.save(event);
    }

    @Override
    @Transactional
    public List<OutboxEventToPublish> claimDuePendingEvents(String publisherOwner, int batchSize) {
        Instant now = clock.instant();
        Instant lockExpiresAt = now.plus(outboxProperties.publisher().publishLockTimeout());
        return outboxEventRepository.claimDuePendingEvents(now, publisherOwner, lockExpiresAt, batchSize);
    }

    @Override
    @Transactional
    public void markPublished(UUID eventId, String publisherOwner) {
        Instant now = clock.instant();
        int updated = outboxEventRepository.markPublished(eventId, publisherOwner, now);
        if (updated == 0) {
            throw new IllegalStateException("Could not mark outbox event published: " + eventId);
        }
    }

    @Override
    @Transactional
    public void markPendingForRetry(UUID eventId, String publisherOwner, Instant nextAttemptAt, String error) {
        Instant now = clock.instant();
        int updated = outboxEventRepository.markPendingForRetry(
                eventId, publisherOwner, nextAttemptAt, error, now
        );
        if (updated == 0) {
            throw new IllegalStateException("Could not mark outbox event pending for retry: " + eventId);
        }
    }

    @Override
    @Transactional
    public void markPublishFailed(UUID eventId, String publisherOwner, String error) {
        Instant now = clock.instant();
        int updated = outboxEventRepository.markFailed(eventId, publisherOwner, error, now);
        if (updated == 0) {
            throw new IllegalStateException("Could not mark outbox event failed: " + eventId);
        }
    }
}

