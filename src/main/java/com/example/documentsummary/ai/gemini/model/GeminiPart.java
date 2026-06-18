package com.example.documentsummary.ai.gemini.model;

public record GeminiPart(
        String text
) {
    public GeminiPart {
        if (text == null) {
            throw new IllegalArgumentException("text must not be null");
        }

        text = text.trim();
    }

    public static GeminiPart text(String text) {
        if (text == null) {
            throw new IllegalArgumentException("text must not be null");
        }

        String trimmed = text.trim();

        if (trimmed.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
        return new GeminiPart(trimmed);
    }
}
