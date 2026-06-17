package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiUsageMetadata(
        int promptTokenCount,
        int candidatesTokenCount,
        int totalTokenCount
) {
}
