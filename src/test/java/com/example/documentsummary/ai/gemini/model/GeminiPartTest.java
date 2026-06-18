package com.example.documentsummary.ai.gemini.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiPartTest {

    @Test
    void rejectsNullText() {
        assertThatThrownBy(() -> new GeminiPart(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("text must not be null");
    }

    @Test
    void rejectsBlankText() {
        assertThatThrownBy(() -> GeminiPart.text("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("text must not be blank");
    }

    @Test
    void trimsText() {
        GeminiPart part = new GeminiPart("  hello  ");

        assertThat(part.text()).isEqualTo("hello");
    }

    @Test
    void textFactoryCreatesTextPart() {
        GeminiPart part = GeminiPart.text("content");

        assertThat(part.text()).isEqualTo("content");
    }
}
