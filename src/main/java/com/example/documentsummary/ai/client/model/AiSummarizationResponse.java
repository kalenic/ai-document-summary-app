package com.example.documentsummary.ai.client.model;

public record AiSummarizationResponse(
        String summaryText,
        AiTokenUsage tokenUsage
) {
    public AiSummarizationResponse {
        if (summaryText == null) {
            throw new IllegalArgumentException("summaryText must not be null");
        }
        if (tokenUsage == null) {
            throw new IllegalArgumentException("tokenUsage must not be null");
        }

        if (summaryText.isBlank()) {
            throw new IllegalArgumentException("summaryText must not be blank");
        }

        summaryText = summaryText.trim();
    }
}
