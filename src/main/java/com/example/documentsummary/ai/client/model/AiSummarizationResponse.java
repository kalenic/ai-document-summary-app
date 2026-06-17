package com.example.documentsummary.ai.client.model;

import java.util.Objects;

public record AiSummarizationResponse(
        String summaryText,
        AiTokenUsage tokenUsage
) {
    public AiSummarizationResponse {
        summaryText = Objects.requireNonNull(summaryText, "summaryText must not be null");
        tokenUsage = Objects.requireNonNull(tokenUsage, "tokenUsage must not be null");

        if (summaryText.isBlank()) {
            throw new IllegalArgumentException("summaryText must not be blank");
        }

        summaryText = summaryText.trim();
    }
}
