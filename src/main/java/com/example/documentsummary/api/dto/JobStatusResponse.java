package com.example.documentsummary.api.dto;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;

import java.time.Instant;
import java.util.UUID;

public record JobStatusResponse(
        UUID jobId,
        SummaryJobStatus status,
        SummaryResultType resultType,
        String summary,
        JobErrorResponse error,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode,
        AiSummaryMode selectedMode,
        String selectedProvider,
        String selectedModel,
        Instant createdAt,
        Instant completedAt,
        Instant failedAt,
        Instant resultExpiresAt
) {
}

