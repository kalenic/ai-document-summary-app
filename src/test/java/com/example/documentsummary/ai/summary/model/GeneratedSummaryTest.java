package com.example.documentsummary.ai.summary.model;

import com.example.documentsummary.ai.client.model.AiTokenUsage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeneratedSummaryTest {

    private static final AiTokenUsage TOKEN_USAGE = AiTokenUsage.estimated(10, 5);

    @Test
    void rejectsNullSummaryText() {
        assertThatThrownBy(() -> new GeneratedSummary(null, 1, TOKEN_USAGE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("summaryText must not be null");
    }

    @Test
    void rejectsBlankSummaryText() {
        assertThatThrownBy(() -> new GeneratedSummary(" ", 1, TOKEN_USAGE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("summaryText must not be blank");
    }

    @Test
    void rejectsNonPositiveAiCallCount() {
        assertThatThrownBy(() -> new GeneratedSummary("summary", 0, TOKEN_USAGE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("aiCallCount must be positive");
    }

    @Test
    void rejectsNullTokenUsage() {
        assertThatThrownBy(() -> new GeneratedSummary("summary", 1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("tokenUsage must not be null");
    }

    @Test
    void trimsSummaryText() {
        GeneratedSummary summary = new GeneratedSummary("  summary  ", 1, TOKEN_USAGE);

        assertThat(summary.summaryText()).isEqualTo("summary");
    }

    @Test
    void acceptsValidSummary() {
        GeneratedSummary summary = new GeneratedSummary("summary", 2, TOKEN_USAGE);

        assertThat(summary.summaryText()).isEqualTo("summary");
        assertThat(summary.aiCallCount()).isEqualTo(2);
        assertThat(summary.tokenUsage()).isEqualTo(TOKEN_USAGE);
    }
}
