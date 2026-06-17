package com.example.documentsummary.ai.client.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiTokenUsageTest {

    @Test
    void rejectsNegativeInputTokens() {
        assertThatThrownBy(() -> new AiTokenUsage(-1, 5, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("inputTokens must not be negative");
    }

    @Test
    void rejectsNegativeOutputTokens() {
        assertThatThrownBy(() -> new AiTokenUsage(5, -1, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("outputTokens must not be negative");
    }

    @Test
    void rejectsNegativeTotalTokens() {
        assertThatThrownBy(() -> new AiTokenUsage(5, 5, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("totalTokens must not be negative");
    }

    @Test
    void rejectsTotalTokensNotEqualToInputPlusOutput() {
        assertThatThrownBy(() -> new AiTokenUsage(5, 5, 9))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("totalTokens must equal inputTokens + outputTokens");
    }

    @Test
    void acceptsValidUsage() {
        AiTokenUsage usage = new AiTokenUsage(10, 20, 30);

        assertThat(usage.inputTokens()).isEqualTo(10);
        assertThat(usage.outputTokens()).isEqualTo(20);
        assertThat(usage.totalTokens()).isEqualTo(30);
    }
}
