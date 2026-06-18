package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GeminiGenerateContentRequest(
        GeminiContent systemInstruction,
        List<GeminiContent> contents,
        GeminiGenerationConfig generationConfig
) {
    public GeminiGenerateContentRequest {
        if (systemInstruction == null) {
            throw new IllegalArgumentException("systemInstruction must not be null");
        }
        if (contents == null) {
            throw new IllegalArgumentException("contents must not be null");
        }
        if (generationConfig == null) {
            throw new IllegalArgumentException("generationConfig must not be null");
        }

        contents = List.copyOf(contents);

        if (contents.isEmpty()) {
            throw new IllegalArgumentException("contents must not be empty");
        }
    }
}
