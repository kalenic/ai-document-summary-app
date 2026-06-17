package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GeminiGenerationConfig(
        Integer maxOutputTokens
) {
    public GeminiGenerationConfig {
        if (maxOutputTokens == null || maxOutputTokens <= 0) {
            throw new IllegalArgumentException("maxOutputTokens must be positive");
        }
    }
}
