package com.example.documentsummary.ai.openai.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiError(
        String code,
        String message,
        String type
) {
}
