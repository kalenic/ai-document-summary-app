package com.example.documentsummary.ai.plan;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;

import java.util.Objects;

public record AiPlanningInput(
        AiSummaryMode requestedMode,
        AiSelectionType selectionType,
        ContentMetrics contentMetrics,
        TokenEstimate tokenEstimate
) {
    public AiPlanningInput {
        selectionType = Objects.requireNonNull(selectionType, "selectionType must not be null");
        contentMetrics = Objects.requireNonNull(contentMetrics, "contentMetrics must not be null");
        tokenEstimate = Objects.requireNonNull(tokenEstimate, "tokenEstimate must not be null");

        if (selectionType == AiSelectionType.MANUAL) {
            requestedMode = Objects.requireNonNull(requestedMode, "requestedMode must not be null for MANUAL selection");
        }
    }
}
