package com.example.documentsummary.outbox;

import com.example.documentsummary.outbox.view.OutboxEventToPublish;

import java.time.Instant;
import java.util.List;

public interface OutboxEventRepositoryCustom {

    List<OutboxEventToPublish> claimDuePendingEvents(
            Instant now,
            String publisherOwner,
            Instant lockExpiresAt,
            int batchSize
    );
}
