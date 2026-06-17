package com.example.documentsummary.ai.summary.model;

import java.util.Objects;

public record GeneratedSummary(
        String summaryText,
        int aiCallCount
) {
    public GeneratedSummary {
        summaryText = Objects.requireNonNull(summaryText, "summaryText must not be null");

        if (summaryText.isBlank()) {
            throw new IllegalArgumentException("summaryText must not be blank");
        }
        if (aiCallCount <= 0) {
            throw new IllegalArgumentException("aiCallCount must be positive");
        }

        summaryText = summaryText.trim();
    }
}
