package com.example.documentsummary.ai.anthropic.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnthropicMessagesRequestTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rejectsNullModel() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest(null, 100, "system", List.of(AnthropicMessage.user("content"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("model must not be null");
    }

    @Test
    void rejectsNullSystem() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest("model", 100, null, List.of(AnthropicMessage.user("content"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("system must not be null");
    }

    @Test
    void rejectsNullMessages() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest("model", 100, "system", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("messages must not be null");
    }

    @Test
    void rejectsBlankModel() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest(" ", 100, "system", List.of(AnthropicMessage.user("content"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("model must not be blank");
    }

    @Test
    void rejectsBlankSystem() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest("model", 100, " ", List.of(AnthropicMessage.user("content"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("system must not be blank");
    }

    @Test
    void rejectsNullMaxTokens() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest("model", null, "system", List.of(AnthropicMessage.user("content"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxTokens must be positive");
    }

    @Test
    void rejectsNonPositiveMaxTokens() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest("model", 0, "system", List.of(AnthropicMessage.user("content"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxTokens must be positive");
    }

    @Test
    void rejectsEmptyMessages() {
        assertThatThrownBy(() -> new AnthropicMessagesRequest("model", 100, "system", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("messages must not be empty");
    }

    @Test
    void trimsModelAndSystem() {
        AnthropicMessagesRequest request = new AnthropicMessagesRequest(
                "  model  ",
                100,
                "  system  ",
                List.of(AnthropicMessage.user("content"))
        );

        assertThat(request.model()).isEqualTo("model");
        assertThat(request.system()).isEqualTo("system");
    }

    @Test
    void serializesMaxTokensAsSnakeCase() throws Exception {
        String json = objectMapper.writeValueAsString(new AnthropicMessagesRequest(
                "claude-3-5-sonnet",
                1234,
                "system",
                List.of(AnthropicMessage.user("user content"))
        ));

        assertThat(json).contains("\"max_tokens\":1234");
        assertThat(json).doesNotContain("maxTokens");
    }
}
