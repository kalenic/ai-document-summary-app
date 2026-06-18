package com.example.documentsummary.ai.client.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiSummarizationResponseTest {

    @Test
    void rejectsNullSummaryText() {
        assertThatThrownBy(() -> new AiSummarizationResponse(null, new AiTokenUsage(1, 1, 2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("summaryText must not be null");
    }

    @Test
    void rejectsBlankSummaryText() {
        assertThatThrownBy(() -> new AiSummarizationResponse(" ", new AiTokenUsage(1, 1, 2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("summaryText must not be blank");
    }

    @Test
    void rejectsNullTokenUsage() {
        assertThatThrownBy(() -> new AiSummarizationResponse("summary", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("tokenUsage must not be null");
    }

    @Test
    void trimsSummaryText() {
        AiSummarizationResponse response = new AiSummarizationResponse("  summary  ", new AiTokenUsage(1, 1, 2));

        assertThat(response.summaryText()).isEqualTo("summary");
    }
}
