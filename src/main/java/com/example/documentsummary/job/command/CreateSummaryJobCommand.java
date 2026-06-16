package com.example.documentsummary.job.command;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;

import java.time.Instant;
import java.util.UUID;

public record CreateSummaryJobCommand(
        UUID jobId,
        String originalFilename,
        String contentType,
        long fileSizeBytes,
        String storageBucket,
        String storageKey,
        Instant storageExpiresAt,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode
) {
}

