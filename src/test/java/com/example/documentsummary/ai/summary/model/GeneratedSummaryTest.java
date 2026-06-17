package com.example.documentsummary.ai.summary.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeneratedSummaryTest {

    @Test
    void rejectsNullSummaryText() {
        assertThatThrownBy(() -> new GeneratedSummary(null, 1))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("summaryText must not be null");
    }

    @Test
    void rejectsBlankSummaryText() {
        assertThatThrownBy(() -> new GeneratedSummary(" ", 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("summaryText must not be blank");
    }

    @Test
    void rejectsNonPositiveAiCallCount() {
        assertThatThrownBy(() -> new GeneratedSummary("summary", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("aiCallCount must be positive");
    }

    @Test
    void trimsSummaryText() {
        GeneratedSummary summary = new GeneratedSummary("  summary  ", 1);

        assertThat(summary.summaryText()).isEqualTo("summary");
    }

    @Test
    void acceptsValidSummary() {
        GeneratedSummary summary = new GeneratedSummary("summary", 2);

        assertThat(summary.summaryText()).isEqualTo("summary");
        assertThat(summary.aiCallCount()).isEqualTo(2);
    }
}
