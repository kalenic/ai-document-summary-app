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
import java.util.Objects;
import java.util.UUID;

@Service
public class DefaultOutboxEventService implements OutboxEventService {

    private static final String EXHAUSTED_STALE_PUBLISHING_ERROR =
            "Outbox publishing lock expired after max publish attempts";

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxProperties outboxProperties;
    private final Clock clock;

    public DefaultOutboxEventService(
            OutboxEventRepository outboxEventRepository,
            OutboxProperties outboxProperties,
            Clock clock
    ) {
        this.outboxEventRepository = Objects.requireNonNull(
                outboxEventRepository,
                "outboxEventRepository must not be null"
        );
        this.outboxProperties = Objects.requireNonNull(outboxProperties, "outboxProperties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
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

    @Override
    @Transactional
    public int recoverStalePublishingEvents() {
        Instant now = clock.instant();
        int batchSize = outboxProperties.stalePublishingRecovery().batchSize();

        int failed = outboxEventRepository.markExhaustedStalePublishingEventsFailed(
                now,
                EXHAUSTED_STALE_PUBLISHING_ERROR,
                batchSize
        );

        int remainingBatchSize = Math.max(0, batchSize - failed);
        if (remainingBatchSize == 0) {
            return failed;
        }

        List<UUID> staleEventIds = outboxEventRepository.findStalePublishingEvents(now, remainingBatchSize);

        int reset = 0;
        for (UUID eventId : staleEventIds) {
            int updated = outboxEventRepository.resetStalePublishingToPending(eventId, now, now);
            if (updated == 1) {
                reset++;
            }
        }

        return failed + reset;
    }

    @Override
    @Transactional
    public int cleanupOldTerminalEvents() {
        Instant now = clock.instant();
        var cleanup = outboxProperties.cleanup();
        Instant publishedBefore = now.minus(cleanup.publishedRetention());
        Instant failedBefore = now.minus(cleanup.failedRetention());
        int batchSize = cleanup.batchSize();

        int deletedPublished = outboxEventRepository.deleteOldPublishedEvents(publishedBefore, batchSize);
        int deletedFailed = outboxEventRepository.deleteOldFailedEvents(failedBefore, batchSize);

        return deletedPublished + deletedFailed;
    }
}

