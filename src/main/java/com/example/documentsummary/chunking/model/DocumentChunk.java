package com.example.documentsummary.chunking.model;

public record DocumentChunk(
        int index,
        String text,
        int estimatedTokens
) {
    public DocumentChunk {
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
        if (text == null) {
            throw new IllegalArgumentException("text must not be null");
        }
        if (text.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
        if (estimatedTokens < 0) {
            throw new IllegalArgumentException("estimatedTokens must not be negative");
        }
    }
}
