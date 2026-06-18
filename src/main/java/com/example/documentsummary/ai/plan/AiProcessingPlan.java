package com.example.documentsummary.ai.plan;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.job.model.AiSelectionType;

public record AiProcessingPlan(
        AiSummaryMode selectedMode,
        AiSelectionType selectionType,
        AiProfile profile,
        ChunkingPlan chunkingPlan
) {
    public AiProcessingPlan {
        if (selectedMode == null) {
            throw new IllegalArgumentException("selectedMode must not be null");
        }
        if (selectionType == null) {
            throw new IllegalArgumentException("selectionType must not be null");
        }
        if (profile == null) {
            throw new IllegalArgumentException("profile must not be null");
        }
        if (chunkingPlan == null) {
            throw new IllegalArgumentException("chunkingPlan must not be null");
        }

        if (profile.mode() != selectedMode) {
            throw new IllegalArgumentException("profile mode must match selectedMode");
        }
    }
}
