package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Objects;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GeminiGenerateContentRequest(
        GeminiContent systemInstruction,
        List<GeminiContent> contents,
        GeminiGenerationConfig generationConfig
) {
    public GeminiGenerateContentRequest {
        systemInstruction = Objects.requireNonNull(systemInstruction, "systemInstruction must not be null");
        contents = List.copyOf(Objects.requireNonNull(contents, "contents must not be null"));
        generationConfig = Objects.requireNonNull(generationConfig, "generationConfig must not be null");

        if (contents.isEmpty()) {
            throw new IllegalArgumentException("contents must not be empty");
        }
    }
}
