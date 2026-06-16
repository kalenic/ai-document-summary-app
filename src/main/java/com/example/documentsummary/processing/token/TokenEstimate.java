package com.example.documentsummary.processing.token;

public record TokenEstimate(int estimatedInputTokens) {

    public TokenEstimate {
        if (estimatedInputTokens < 0) {
            throw new IllegalArgumentException("estimatedInputTokens must not be negative");
        }
    }
}
