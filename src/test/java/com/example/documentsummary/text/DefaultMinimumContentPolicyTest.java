package com.example.documentsummary.text;

import com.example.documentsummary.config.MinimumContentProperties;
import com.example.documentsummary.text.model.ContentMetrics;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultMinimumContentPolicyTest {

    private final DefaultMinimumContentPolicy policy = new DefaultMinimumContentPolicy(
            new MinimumContentProperties(20, 300, 50, 75)
    );

    @Test
    void meaningfulCharactersBelowThresholdReturnsNoExtractableText() {
        ContentMetrics metrics = new ContentMetrics(15, 15, 3, 10);

        assertThat(policy.evaluate(metrics)).isEqualTo(MinimumContentDecision.NO_EXTRACTABLE_TEXT);
    }

    @Test
    void summarizableCharactersBelowThresholdReturnsInsufficientContent() {
        ContentMetrics metrics = new ContentMetrics(250, 250, 60, 80);

        assertThat(policy.evaluate(metrics)).isEqualTo(MinimumContentDecision.INSUFFICIENT_CONTENT);
    }

    @Test
    void wordCountBelowThresholdReturnsInsufficientContent() {
        ContentMetrics metrics = new ContentMetrics(400, 400, 40, 100);

        assertThat(policy.evaluate(metrics)).isEqualTo(MinimumContentDecision.INSUFFICIENT_CONTENT);
    }

    @Test
    void estimatedTokensBelowThresholdReturnsInsufficientContent() {
        ContentMetrics metrics = new ContentMetrics(400, 400, 60, 70);

        assertThat(policy.evaluate(metrics)).isEqualTo(MinimumContentDecision.INSUFFICIENT_CONTENT);
    }

    @Test
    void validMetricsReturnProcessable() {
        ContentMetrics metrics = new ContentMetrics(500, 400, 60, 100);

        assertThat(policy.evaluate(metrics)).isEqualTo(MinimumContentDecision.PROCESSABLE);
    }
}
