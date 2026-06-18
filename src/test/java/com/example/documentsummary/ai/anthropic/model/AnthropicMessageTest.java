package com.example.documentsummary.ai.anthropic.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnthropicMessageTest {

    @Test
    void rejectsNullRole() {
        assertThatThrownBy(() -> new AnthropicMessage(null, "content"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("role must not be null");
    }

    @Test
    void rejectsNullContent() {
        assertThatThrownBy(() -> new AnthropicMessage("user", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("content must not be null");
    }

    @Test
    void rejectsBlankRole() {
        assertThatThrownBy(() -> new AnthropicMessage(" ", "content"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("role must not be blank");
    }

    @Test
    void rejectsBlankContent() {
        assertThatThrownBy(() -> new AnthropicMessage("user", " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("content must not be blank");
    }

    @Test
    void rejectsUnsupportedRole() {
        assertThatThrownBy(() -> new AnthropicMessage("system", "content"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("role must be user or assistant");
    }

    @Test
    void trimsRoleAndContent() {
        AnthropicMessage message = new AnthropicMessage("  user  ", "  content  ");

        assertThat(message.role()).isEqualTo("user");
        assertThat(message.content()).isEqualTo("content");
    }

    @Test
    void userFactoryCreatesUserMessage() {
        AnthropicMessage message = AnthropicMessage.user("hello");

        assertThat(message.role()).isEqualTo("user");
        assertThat(message.content()).isEqualTo("hello");
    }
}
