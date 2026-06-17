package com.example.documentsummary.ai.gemini.model;

import java.util.Objects;

public record GeminiPart(
        String text
) {
    public GeminiPart {
        text = Objects.requireNonNull(text, "text must not be null").trim();
    }

    public static GeminiPart text(String text) {
        String trimmed = Objects.requireNonNull(text, "text must not be null").trim();
        if (trimmed.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
        return new GeminiPart(trimmed);
    }
}
