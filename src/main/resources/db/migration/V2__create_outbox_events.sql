CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,

    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id UUID NOT NULL,

    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,

    status VARCHAR(30) NOT NULL,

    publisher_owner VARCHAR(255),
    publish_lock_expires_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,

    publish_attempt_count INTEGER NOT NULL DEFAULT 0,
    max_publish_attempts INTEGER NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMPTZ NOT NULL,

    last_publish_error VARCHAR(1000),

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_outbox_events_status
        CHECK (status IN ('PENDING', 'PUBLISHING', 'PUBLISHED', 'FAILED')),

    CONSTRAINT chk_outbox_events_aggregate_type
        CHECK (aggregate_type IN ('SUMMARY_JOB')),

    CONSTRAINT chk_outbox_events_event_type
        CHECK (event_type IN ('SUMMARY_JOB_PROCESSING_REQUESTED')),

    CONSTRAINT chk_outbox_events_attempts_valid
        CHECK (
            publish_attempt_count >= 0
            AND max_publish_attempts > 0
            AND publish_attempt_count <= max_publish_attempts
        ),

    CONSTRAINT chk_outbox_events_publishing_lock
        CHECK (
            (status = 'PUBLISHING' AND publisher_owner IS NOT NULL AND publish_lock_expires_at IS NOT NULL)
            OR
            (status <> 'PUBLISHING' AND publisher_owner IS NULL AND publish_lock_expires_at IS NULL)
        ),

    CONSTRAINT chk_outbox_events_published_timestamp
        CHECK (
            (status = 'PUBLISHED' AND published_at IS NOT NULL)
            OR
            (status <> 'PUBLISHED' AND published_at IS NULL)
        ),

    CONSTRAINT chk_outbox_events_failed_error
        CHECK (
            (status = 'FAILED' AND last_publish_error IS NOT NULL)
            OR
            (status <> 'FAILED')
        )
);

CREATE INDEX idx_outbox_events_pending_due
ON outbox_events (next_attempt_at, created_at)
WHERE status = 'PENDING';

CREATE INDEX idx_outbox_events_publishing_lock_expired
ON outbox_events (publish_lock_expires_at)
WHERE status = 'PUBLISHING';

CREATE INDEX idx_outbox_events_published_at
ON outbox_events (published_at)
WHERE status = 'PUBLISHED';

CREATE INDEX idx_outbox_events_failed_updated_at
ON outbox_events (updated_at)
WHERE status = 'FAILED';

CREATE INDEX idx_outbox_events_aggregate
ON outbox_events (aggregate_type, aggregate_id);

