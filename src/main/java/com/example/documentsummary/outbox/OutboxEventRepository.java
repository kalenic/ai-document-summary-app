package com.example.documentsummary.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID>, OutboxEventRepositoryCustom {

    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'PUBLISHED',
            published_at = :now,
            last_publish_error = NULL,
            publisher_owner = NULL,
            publish_lock_expires_at = NULL,
            updated_at = :now,
            version = version + 1
        WHERE id = :id
          AND publisher_owner = :publisherOwner
        """, nativeQuery = true)
    int markPublished(
            @Param("id") UUID id,
            @Param("publisherOwner") String publisherOwner,
            @Param("now") Instant now
    );

    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'PENDING',
            publisher_owner = NULL,
            publish_lock_expires_at = NULL,
            next_attempt_at = :nextAttemptAt,
            last_publish_error = :error,
            published_at = NULL,
            updated_at = :now,
            version = version + 1
        WHERE id = :id
          AND publisher_owner = :publisherOwner
        """, nativeQuery = true)
    int markPendingForRetry(
            @Param("id") UUID id,
            @Param("publisherOwner") String publisherOwner,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("error") String error,
            @Param("now") Instant now
    );

    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'FAILED',
            publisher_owner = NULL,
            publish_lock_expires_at = NULL,
            published_at = NULL,
            next_attempt_at = :now,
            last_publish_error = :error,
            updated_at = :now,
            version = version + 1
        WHERE id = :id
          AND publisher_owner = :publisherOwner
        """, nativeQuery = true)
    int markFailed(
            @Param("id") UUID id,
            @Param("publisherOwner") String publisherOwner,
            @Param("error") String error,
            @Param("now") Instant now
    );

    @Query(value = """
        SELECT id
        FROM outbox_events
        WHERE status = 'PUBLISHING'
          AND publish_lock_expires_at < :now
          AND publish_attempt_count < max_publish_attempts
        ORDER BY updated_at
        LIMIT :batchSize
        """, nativeQuery = true)
    List<UUID> findStalePublishingEvents(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'PENDING',
            publisher_owner = NULL,
            publish_lock_expires_at = NULL,
            next_attempt_at = :nextAttemptAt,
            updated_at = :now,
            version = version + 1
        WHERE id = :id
          AND status = 'PUBLISHING'
        """, nativeQuery = true)
    int resetStalePublishingToPending(
            @Param("id") UUID id,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("now") Instant now
    );

    @Modifying
    @Transactional
    @Query(value = """
        UPDATE outbox_events
        SET status = 'FAILED',
            publisher_owner = NULL,
            publish_lock_expires_at = NULL,
            published_at = NULL,
            next_attempt_at = :now,
            last_publish_error = :error,
            updated_at = :now,
            version = version + 1
        WHERE id IN (
            SELECT id
            FROM outbox_events
            WHERE status = 'PUBLISHING'
              AND publish_lock_expires_at < :now
              AND publish_attempt_count >= max_publish_attempts
            ORDER BY publish_lock_expires_at ASC
            LIMIT :batchSize
        )
        """, nativeQuery = true)
    int markExhaustedStalePublishingEventsFailed(
            @Param("now") Instant now,
            @Param("error") String error,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM outbox_events
        WHERE id IN (
            SELECT id
            FROM outbox_events
            WHERE status = 'PUBLISHED'
              AND published_at < :publishedBefore
            ORDER BY published_at
            LIMIT :batchSize
        )
        """, nativeQuery = true)
    int deleteOldPublishedEvents(
            @Param("publishedBefore") Instant publishedBefore,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM outbox_events
        WHERE id IN (
            SELECT id
            FROM outbox_events
            WHERE status = 'FAILED'
              AND updated_at < :failedBefore
            ORDER BY updated_at
            LIMIT :batchSize
        )
        """, nativeQuery = true)
    int deleteOldFailedEvents(
            @Param("failedBefore") Instant failedBefore,
            @Param("batchSize") int batchSize
    );
}

