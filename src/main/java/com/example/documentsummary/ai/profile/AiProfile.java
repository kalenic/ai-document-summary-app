package com.example.documentsummary.ai.profile;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;

public record AiProfile(
        String profileId,
        AiSummaryMode mode,
        AiProvider provider,
        String model,
        int maxInputTokens,
        int maxOutputTokens,
        int maxTokensPerChunk,
        int chunkOverlapTokens,
        int priority,
        boolean enabled
) {
    public AiProfile {
        if (profileId == null) {
            throw new IllegalArgumentException("profileId must not be null");
        }
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }
        if (provider == null) {
            throw new IllegalArgumentException("provider must not be null");
        }
        if (model == null) {
            throw new IllegalArgumentException("model must not be null");
        }

        profileId = profileId.trim();
        model = model.trim();

        if (profileId.isBlank()) {
            throw new IllegalArgumentException("profileId must not be blank");
        }
        if (model.isBlank()) {
            throw new IllegalArgumentException("model must not be blank");
        }
        if (maxInputTokens <= 0) {
            throw new IllegalArgumentException("maxInputTokens must be positive");
        }
        if (maxOutputTokens <= 0) {
            throw new IllegalArgumentException("maxOutputTokens must be positive");
        }
        if (maxTokensPerChunk <= 0) {
            throw new IllegalArgumentException("maxTokensPerChunk must be positive");
        }
        if (chunkOverlapTokens < 0) {
            throw new IllegalArgumentException("chunkOverlapTokens must not be negative");
        }
        if (chunkOverlapTokens >= maxTokensPerChunk) {
            throw new IllegalArgumentException("chunkOverlapTokens must be smaller than maxTokensPerChunk");
        }
        if (priority <= 0) {
            throw new IllegalArgumentException("priority must be positive");
        }
    }
}
