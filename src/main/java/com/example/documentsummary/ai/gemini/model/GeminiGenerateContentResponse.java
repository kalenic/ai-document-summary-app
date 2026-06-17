package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiGenerateContentResponse(
        List<GeminiCandidate> candidates,
        GeminiPromptFeedback promptFeedback,
        GeminiUsageMetadata usageMetadata
) {
}
