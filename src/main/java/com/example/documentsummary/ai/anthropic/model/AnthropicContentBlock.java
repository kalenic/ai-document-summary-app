package com.example.documentsummary.ai.anthropic.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnthropicContentBlock(
        String type,
        String text
) {
}
