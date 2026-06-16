package com.example.documentsummary.outbox;

import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventType;
import com.example.documentsummary.outbox.view.OutboxEventToPublish;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public class OutboxEventRepositoryImpl implements OutboxEventRepositoryCustom {

    private static final String CLAIM_SQL = """
            WITH events_to_claim AS (
                SELECT id
                FROM outbox_events
                WHERE status = 'PENDING'
                  AND next_attempt_at <= ?
                  AND publish_attempt_count < max_publish_attempts
                ORDER BY created_at
                LIMIT ?
                FOR UPDATE SKIP LOCKED
            )
            UPDATE outbox_events e
            SET status = 'PUBLISHING',
                publisher_owner = ?,
                publish_lock_expires_at = ?,
                publish_attempt_count = e.publish_attempt_count + 1,
                last_publish_error = NULL,
                updated_at = ?,
                version = e.version + 1
            FROM events_to_claim c
            WHERE e.id = c.id
RETURNING
    e.id,
    e.aggregate_type,
    e.aggregate_id,
    e.event_type,
    e.payload::text AS payload
            """;

    private final JdbcTemplate jdbcTemplate;

    public OutboxEventRepositoryImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<OutboxEventToPublish> claimDuePendingEvents(
            Instant now,
            String publisherOwner,
            Instant lockExpiresAt,
            int batchSize
    ) {
        return jdbcTemplate.query(
                CLAIM_SQL,
                (rs, rowNum) -> mapRow(rs),
                Timestamp.from(now),
                batchSize,
                publisherOwner,
                Timestamp.from(lockExpiresAt),
                Timestamp.from(now)
        );
    }

    private static OutboxEventToPublish mapRow(ResultSet rs) throws SQLException {
        return new OutboxEventToPublish(
                rs.getObject("id", UUID.class),
                AggregateType.valueOf(rs.getString("aggregate_type")),
                rs.getObject("aggregate_id", UUID.class),
                OutboxEventType.valueOf(rs.getString("event_type")),
                rs.getString("payload")
        );
    }
}
