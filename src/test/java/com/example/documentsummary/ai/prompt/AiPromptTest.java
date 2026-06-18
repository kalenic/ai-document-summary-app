package com.example.documentsummary.ai.prompt;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiPromptTest {

    @Test
    void rejectsNullSystemInstruction() {
        assertThatThrownBy(() -> new AiPrompt(null, "user", "source"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("systemInstruction must not be null");
    }

    @Test
    void rejectsNullUserInstruction() {
        assertThatThrownBy(() -> new AiPrompt("system", null, "source"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("userInstruction must not be null");
    }

    @Test
    void rejectsNullSourceText() {
        assertThatThrownBy(() -> new AiPrompt("system", "user", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("sourceText must not be null");
    }

    @Test
    void rejectsBlankSystemInstruction() {
        assertThatThrownBy(() -> new AiPrompt(" ", "user", "source"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("systemInstruction must not be blank");
    }

    @Test
    void rejectsBlankUserInstruction() {
        assertThatThrownBy(() -> new AiPrompt("system", " ", "source"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("userInstruction must not be blank");
    }

    @Test
    void rejectsBlankSourceText() {
        assertThatThrownBy(() -> new AiPrompt("system", "user", " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("sourceText must not be blank");
    }

    @Test
    void trimsAllFields() {
        AiPrompt prompt = new AiPrompt("  system  ", "  user  ", "  source  ");

        assertThat(prompt.systemInstruction()).isEqualTo("system");
        assertThat(prompt.userInstruction()).isEqualTo("user");
        assertThat(prompt.sourceText()).isEqualTo("source");
    }

    @Test
    void acceptsValidPrompt() {
        AiPrompt prompt = new AiPrompt("system", "user", "source");

        assertThat(prompt.systemInstruction()).isEqualTo("system");
        assertThat(prompt.userInstruction()).isEqualTo("user");
        assertThat(prompt.sourceText()).isEqualTo("source");
    }
}
