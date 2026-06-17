package com.example.documentsummary.ai.anthropic.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnthropicMessagesResponse(
        List<AnthropicContentBlock> content,
        AnthropicUsage usage,
        AnthropicError error
) {
}
