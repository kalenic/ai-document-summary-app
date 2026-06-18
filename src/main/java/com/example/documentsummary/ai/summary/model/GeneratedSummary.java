package com.example.documentsummary.ai.summary.model;

import com.example.documentsummary.ai.client.model.AiTokenUsage;

public record GeneratedSummary(
        String summaryText,
        int aiCallCount,
        AiTokenUsage tokenUsage
) {
    public GeneratedSummary {
        if (summaryText == null) {
            throw new IllegalArgumentException("summaryText must not be null");
        }
        if (tokenUsage == null) {
            throw new IllegalArgumentException("tokenUsage must not be null");
        }

        if (summaryText.isBlank()) {
            throw new IllegalArgumentException("summaryText must not be blank");
        }
        if (aiCallCount <= 0) {
            throw new IllegalArgumentException("aiCallCount must be positive");
        }

        summaryText = summaryText.trim();
    }
}
