package com.example.documentsummary.ai.openai.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiResponsesRequestTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rejectsNullModel() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest(null, "instructions", "input", 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("model must not be null");
    }

    @Test
    void rejectsNullInstructions() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest("model", null, "input", 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("instructions must not be null");
    }

    @Test
    void rejectsNullInput() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest("model", "instructions", null, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("input must not be null");
    }

    @Test
    void rejectsBlankModel() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest(" ", "instructions", "input", 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("model must not be blank");
    }

    @Test
    void rejectsBlankInstructions() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest("model", " ", "input", 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("instructions must not be blank");
    }

    @Test
    void rejectsBlankInput() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest("model", "instructions", " ", 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("input must not be blank");
    }

    @Test
    void rejectsNonPositiveMaxOutputTokens() {
        assertThatThrownBy(() -> new OpenAiResponsesRequest("model", "instructions", "input", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxOutputTokens must be positive");
    }

    @Test
    void trimsTextFields() {
        OpenAiResponsesRequest request = new OpenAiResponsesRequest(
                "  model  ",
                "  instructions  ",
                "  input  ",
                100
        );

        assertThat(request.model()).isEqualTo("model");
        assertThat(request.instructions()).isEqualTo("instructions");
        assertThat(request.input()).isEqualTo("input");
    }

    @Test
    void serializesMaxOutputTokensAsSnakeCase() throws Exception {
        String json = objectMapper.writeValueAsString(new OpenAiResponsesRequest(
                "gpt-4o-mini",
                "system",
                "user input",
                1234
        ));

        assertThat(json).contains("\"max_output_tokens\":1234");
        assertThat(json).doesNotContain("maxOutputTokens");
    }
}
