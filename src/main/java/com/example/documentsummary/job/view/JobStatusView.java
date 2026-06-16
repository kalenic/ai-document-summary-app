package com.example.documentsummary.job.view;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;

import java.time.Instant;
import java.util.UUID;

public record JobStatusView(
        UUID jobId,
        SummaryJobStatus status,
        SummaryResultType resultType,
        String summary,
        SummaryJobErrorCode errorCode,
        String errorMessage,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode,
        AiSummaryMode selectedMode,
        AiProvider selectedProvider,
        String selectedModel,
        Instant createdAt,
        Instant completedAt,
        Instant failedAt,
        Instant resultExpiresAt
) {
}

