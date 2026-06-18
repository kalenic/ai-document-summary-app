package com.example.documentsummary.ai.plan;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;

public record AiPlanningInput(
        AiSummaryMode requestedMode,
        AiSelectionType selectionType,
        ContentMetrics contentMetrics,
        TokenEstimate tokenEstimate
) {
    public AiPlanningInput {
        if (selectionType == null) {
            throw new IllegalArgumentException("selectionType must not be null");
        }
        if (contentMetrics == null) {
            throw new IllegalArgumentException("contentMetrics must not be null");
        }
        if (tokenEstimate == null) {
            throw new IllegalArgumentException("tokenEstimate must not be null");
        }

        if (selectionType == AiSelectionType.MANUAL && requestedMode == null) {
            throw new IllegalArgumentException("requestedMode must not be null for MANUAL selection");
        }
    }
}
