package com.example.documentsummary.ai.openai.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiResponsesResponse(
        @JsonProperty("output_text") String outputText,
        OpenAiUsage usage,
        OpenAiError error
) {
}
