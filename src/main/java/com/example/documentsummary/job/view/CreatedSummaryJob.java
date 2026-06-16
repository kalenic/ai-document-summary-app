package com.example.documentsummary.job.view;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobStatus;

import java.util.UUID;

public record CreatedSummaryJob(
        UUID jobId,
        SummaryJobStatus status,
        AiSelectionType selectionType,
        AiSummaryMode requestedMode
) {}

