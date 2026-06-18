package com.example.documentsummary.ai.anthropic.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnthropicMessagesRequest(
        String model,
        @JsonProperty("max_tokens") Integer maxTokens,
        String system,
        List<AnthropicMessage> messages
) {
    public AnthropicMessagesRequest {
        if (model == null) {
            throw new IllegalArgumentException("model must not be null");
        }
        if (system == null) {
            throw new IllegalArgumentException("system must not be null");
        }
        if (messages == null) {
            throw new IllegalArgumentException("messages must not be null");
        }

        model = model.trim();
        system = system.trim();
        messages = List.copyOf(messages);

        if (model.isBlank()) {
            throw new IllegalArgumentException("model must not be blank");
        }
        if (system.isBlank()) {
            throw new IllegalArgumentException("system must not be blank");
        }
        if (maxTokens == null || maxTokens <= 0) {
            throw new IllegalArgumentException("maxTokens must be positive");
        }
        if (messages.isEmpty()) {
            throw new IllegalArgumentException("messages must not be empty");
        }
    }
}
