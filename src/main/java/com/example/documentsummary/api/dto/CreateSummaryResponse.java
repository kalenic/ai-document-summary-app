package com.example.documentsummary.api.dto;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobStatus;

import java.util.UUID;

public record CreateSummaryResponse(
        UUID jobId,
        SummaryJobStatus status,
        String statusUrl,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode
) {
}

