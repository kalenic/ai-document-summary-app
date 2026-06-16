package com.example.documentsummary.job.view;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;

import java.util.UUID;

public record ProcessingJobSnapshot(
        UUID jobId,
        String originalFilename,
        String storageBucket,
        String storageKey,
        String contentType,
        long fileSizeBytes,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode
) {}

