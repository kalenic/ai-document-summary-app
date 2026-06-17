package com.example.documentsummary.ai.gemini.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiGenerationConfigTest {

    @Test
    void rejectsNullMaxOutputTokens() {
        assertThatThrownBy(() -> new GeminiGenerationConfig(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxOutputTokens must be positive");
    }

    @Test
    void rejectsZeroMaxOutputTokens() {
        assertThatThrownBy(() -> new GeminiGenerationConfig(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxOutputTokens must be positive");
    }

    @Test
    void rejectsNegativeMaxOutputTokens() {
        assertThatThrownBy(() -> new GeminiGenerationConfig(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxOutputTokens must be positive");
    }

    @Test
    void acceptsPositiveMaxOutputTokens() {
        assertThatCode(() -> new GeminiGenerationConfig(1234)).doesNotThrowAnyException();
    }
}
