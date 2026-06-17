package com.example.documentsummary.ai.prompt;

import java.util.Objects;

public record AiPrompt(
        String systemInstruction,
        String userInstruction,
        String sourceText
) {
    public AiPrompt {
        systemInstruction = Objects.requireNonNull(systemInstruction, "systemInstruction must not be null");
        userInstruction = Objects.requireNonNull(userInstruction, "userInstruction must not be null");
        sourceText = Objects.requireNonNull(sourceText, "sourceText must not be null");

        systemInstruction = systemInstruction.trim();
        userInstruction = userInstruction.trim();
        sourceText = sourceText.trim();

        if (systemInstruction.isBlank()) {
            throw new IllegalArgumentException("systemInstruction must not be blank");
        }
        if (userInstruction.isBlank()) {
            throw new IllegalArgumentException("userInstruction must not be blank");
        }
        if (sourceText.isBlank()) {
            throw new IllegalArgumentException("sourceText must not be blank");
        }
    }
}
