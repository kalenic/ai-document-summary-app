package com.example.documentsummary.chunking.model;

import java.util.Objects;

public record DocumentChunk(
        int index,
        String text,
        int estimatedTokens
) {
    public DocumentChunk {
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
        text = Objects.requireNonNull(text, "text must not be null");
        if (text.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
        if (estimatedTokens < 0) {
            throw new IllegalArgumentException("estimatedTokens must not be negative");
        }
    }
}
