package com.example.documentsummary.ai.openai.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OpenAiResponsesRequest(
        String model,
        String instructions,
        String input,
        Integer maxOutputTokens
) {
    public OpenAiResponsesRequest {
        if (model == null) {
            throw new IllegalArgumentException("model must not be null");
        }
        if (instructions == null) {
            throw new IllegalArgumentException("instructions must not be null");
        }
        if (input == null) {
            throw new IllegalArgumentException("input must not be null");
        }

        model = model.trim();
        instructions = instructions.trim();
        input = input.trim();

        if (model.isBlank()) {
            throw new IllegalArgumentException("model must not be blank");
        }
        if (instructions.isBlank()) {
            throw new IllegalArgumentException("instructions must not be blank");
        }
        if (input.isBlank()) {
            throw new IllegalArgumentException("input must not be blank");
        }
        if (maxOutputTokens != null && maxOutputTokens <= 0) {
            throw new IllegalArgumentException("maxOutputTokens must be positive");
        }
    }

    @JsonProperty("max_output_tokens")
    public Integer maxOutputTokens() {
        return maxOutputTokens;
    }
}
