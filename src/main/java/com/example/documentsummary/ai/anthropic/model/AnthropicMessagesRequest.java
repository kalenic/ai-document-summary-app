package com.example.documentsummary.ai.anthropic.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnthropicMessagesRequest(
        String model,
        @JsonProperty("max_tokens") Integer maxTokens,
        String system,
        List<AnthropicMessage> messages
) {
    public AnthropicMessagesRequest {
        model = Objects.requireNonNull(model, "model must not be null");
        system = Objects.requireNonNull(system, "system must not be null");
        messages = List.copyOf(Objects.requireNonNull(messages, "messages must not be null"));

        model = model.trim();
        system = system.trim();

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
