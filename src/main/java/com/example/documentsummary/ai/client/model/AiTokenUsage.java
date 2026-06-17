package com.example.documentsummary.ai.client.model;

public record AiTokenUsage(
        int inputTokens,
        int outputTokens,
        int totalTokens
) {
    public AiTokenUsage {
        if (inputTokens < 0) {
            throw new IllegalArgumentException("inputTokens must not be negative");
        }
        if (outputTokens < 0) {
            throw new IllegalArgumentException("outputTokens must not be negative");
        }
        if (totalTokens < 0) {
            throw new IllegalArgumentException("totalTokens must not be negative");
        }
        if (totalTokens != inputTokens + outputTokens) {
            throw new IllegalArgumentException("totalTokens must equal inputTokens + outputTokens");
        }
    }
}
