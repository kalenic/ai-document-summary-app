package com.example.documentsummary.ai.prompt;

public record AiPrompt(
        String systemInstruction,
        String userInstruction,
        String sourceText
) {
    public AiPrompt {
        if (systemInstruction == null) {
            throw new IllegalArgumentException("systemInstruction must not be null");
        }
        if (userInstruction == null) {
            throw new IllegalArgumentException("userInstruction must not be null");
        }
        if (sourceText == null) {
            throw new IllegalArgumentException("sourceText must not be null");
        }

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
