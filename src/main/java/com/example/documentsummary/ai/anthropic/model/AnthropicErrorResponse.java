package com.example.documentsummary.ai.anthropic.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnthropicErrorResponse(
        String type,
        AnthropicError error,
        @JsonProperty("request_id") String requestId
) {
}
