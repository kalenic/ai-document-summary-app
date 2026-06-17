package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiPromptFeedback(
        String blockReason
) {
}
