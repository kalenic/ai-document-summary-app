package com.example.documentsummary.application;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobStatus;

import java.util.UUID;

public record SubmittedSummaryJob(
        UUID jobId,
        SummaryJobStatus status,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode
) {
}
