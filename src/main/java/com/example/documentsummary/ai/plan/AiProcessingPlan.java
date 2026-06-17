package com.example.documentsummary.ai.plan;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.job.model.AiSelectionType;

import java.util.Objects;

public record AiProcessingPlan(
        AiSummaryMode selectedMode,
        AiSelectionType selectionType,
        AiProfile profile,
        ChunkingPlan chunkingPlan
) {
    public AiProcessingPlan {
        selectedMode = Objects.requireNonNull(selectedMode, "selectedMode must not be null");
        selectionType = Objects.requireNonNull(selectionType, "selectionType must not be null");
        profile = Objects.requireNonNull(profile, "profile must not be null");
        chunkingPlan = Objects.requireNonNull(chunkingPlan, "chunkingPlan must not be null");

        if (profile.mode() != selectedMode) {
            throw new IllegalArgumentException("profile mode must match selectedMode");
        }
    }
}
