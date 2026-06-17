package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiErrorResponse(
        GeminiError error
) {
}
