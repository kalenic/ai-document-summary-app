package com.example.documentsummary.outbox.view;

import com.example.documentsummary.outbox.model.AggregateType;
import com.example.documentsummary.outbox.model.OutboxEventType;

import java.util.UUID;

public record OutboxEventToPublish(
        UUID id,
        AggregateType aggregateType,
        UUID aggregateId,
        OutboxEventType eventType,
        String payloadJson
) {
}

