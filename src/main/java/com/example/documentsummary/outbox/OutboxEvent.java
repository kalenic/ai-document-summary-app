package com.example.documentsummary.outbox;

import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventStatus;
import com.example.documentsummary.outbox.model.OutboxEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregate_type", nullable = false, length = 100)
    private AggregateType aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 100)
    private OutboxEventType eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OutboxEventStatus status;

    @Column(name = "publisher_owner", length = 255)
    private String publisherOwner;

    @Column(name = "publish_lock_expires_at", columnDefinition = "TIMESTAMPTZ")
    private Instant publishLockExpiresAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "published_at", columnDefinition = "TIMESTAMPTZ")
    private Instant publishedAt;

    @Column(name = "publish_attempt_count", nullable = false)
    private int publishAttemptCount;

    @Column(name = "max_publish_attempts", nullable = false)
    private int maxPublishAttempts;

    @Column(name = "next_attempt_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant nextAttemptAt;

    @Column(name = "last_publish_error", length = 1000)
    private String lastPublishError;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected OutboxEvent() {
    }

    public UUID getId() {
        return id;
    }

    public AggregateType getAggregateType() {
        return aggregateType;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public OutboxEventType getEventType() {
        return eventType;
    }

    public String getPayload() {
        return payload;
    }

    public OutboxEventStatus getStatus() {
        return status;
    }

    public String getPublisherOwner() {
        return publisherOwner;
    }

    public Instant getPublishLockExpiresAt() {
        return publishLockExpiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public int getPublishAttemptCount() {
        return publishAttemptCount;
    }

    public int getMaxPublishAttempts() {
        return maxPublishAttempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastPublishError() {
        return lastPublishError;
    }

    public long getVersion() {
        return version;
    }

    // setters used by domain services
    void setId(UUID id) {
        this.id = id;
    }

    void setAggregateType(AggregateType aggregateType) {
        this.aggregateType = aggregateType;
    }

    void setAggregateId(UUID aggregateId) {
        this.aggregateId = aggregateId;
    }

    void setEventType(OutboxEventType eventType) {
        this.eventType = eventType;
    }

    void setPayload(String payload) {
        this.payload = payload;
    }

    void setStatus(OutboxEventStatus status) {
        this.status = status;
    }

    void setPublisherOwner(String publisherOwner) {
        this.publisherOwner = publisherOwner;
    }

    void setPublishLockExpiresAt(Instant publishLockExpiresAt) {
        this.publishLockExpiresAt = publishLockExpiresAt;
    }

    void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    void setPublishedAt(Instant publishedAt) {
        this.publishedAt = publishedAt;
    }

    void setPublishAttemptCount(int publishAttemptCount) {
        this.publishAttemptCount = publishAttemptCount;
    }

    void setMaxPublishAttempts(int maxPublishAttempts) {
        this.maxPublishAttempts = maxPublishAttempts;
    }

    void setNextAttemptAt(Instant nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
    }

    void setLastPublishError(String lastPublishError) {
        this.lastPublishError = lastPublishError;
    }

    void setVersion(long version) {
        this.version = version;
    }
}

