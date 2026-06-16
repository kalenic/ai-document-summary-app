package com.example.documentsummary.outbox.summary;

import java.time.Instant;
import java.util.UUID;

public interface SummaryJobEventRecorder {
    void recordProcessingRequested(UUID jobId, Instant nextAttemptAt);
}

