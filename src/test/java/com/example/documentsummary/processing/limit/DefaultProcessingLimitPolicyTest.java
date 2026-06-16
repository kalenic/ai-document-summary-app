package com.example.documentsummary.processing.limit;

import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultProcessingLimitPolicyTest {

    private final DefaultProcessingLimitPolicy policy = new DefaultProcessingLimitPolicy(
            new ProcessingLimitProperties(
                    52_428_800L,
                    500,
                    1_000_000,
                    250_000,
                    100,
                    120,
                    Duration.ofMinutes(20)
            )
    );

    @Test
    void pageCountAboveLimitReturnsTooLarge() {
        ProcessingLimitInput input = input(
                new ContentMetrics(100, 50, 10, 25),
                new TokenEstimate(25),
                new DocumentExtractionMetadata("application/pdf", 501, 100)
        );

        assertThat(policy.evaluate(input)).isEqualTo(ProcessingLimitDecision.TOO_LARGE);
    }

    @Test
    void nullPageCountDoesNotFailByPageCount() {
        ProcessingLimitInput input = input(
                new ContentMetrics(100, 50, 10, 25),
                new TokenEstimate(25),
                new DocumentExtractionMetadata("application/pdf", null, 100)
        );

        assertThat(policy.evaluate(input)).isEqualTo(ProcessingLimitDecision.ALLOWED);
    }

    @Test
    void meaningfulCharacterCountAboveLimitReturnsTooLarge() {
        ProcessingLimitInput input = input(
                new ContentMetrics(2_000_000, 1_000_001, 10, 25),
                new TokenEstimate(25),
                new DocumentExtractionMetadata("text/plain", null, 2_000_000)
        );

        assertThat(policy.evaluate(input)).isEqualTo(ProcessingLimitDecision.TOO_LARGE);
    }

    @Test
    void estimatedInputTokensAboveLimitReturnsTooLarge() {
        ProcessingLimitInput input = input(
                new ContentMetrics(100, 50, 10, 25),
                new TokenEstimate(250_001),
                new DocumentExtractionMetadata("text/plain", null, 100)
        );

        assertThat(policy.evaluate(input)).isEqualTo(ProcessingLimitDecision.TOO_LARGE);
    }

    @Test
    void withinLimitsReturnsAllowed() {
        ProcessingLimitInput input = input(
                new ContentMetrics(500, 400, 60, 100),
                new TokenEstimate(100),
                new DocumentExtractionMetadata("text/plain", 10, 500)
        );

        assertThat(policy.evaluate(input)).isEqualTo(ProcessingLimitDecision.ALLOWED);
    }

    private ProcessingLimitInput input(
            ContentMetrics contentMetrics,
            TokenEstimate tokenEstimate,
            DocumentExtractionMetadata metadata
    ) {
        return new ProcessingLimitInput(contentMetrics, tokenEstimate, metadata);
    }
}
