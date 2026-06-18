package com.example.documentsummary.ai.client.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiTokenUsageTest {

    @Test
    void rejectsNegativeInputTokens() {
        assertThatThrownBy(() -> new AiTokenUsage(-1, 5, 4, AiTokenUsageSource.PROVIDER_REPORTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("inputTokens must not be negative");
    }

    @Test
    void rejectsNegativeOutputTokens() {
        assertThatThrownBy(() -> new AiTokenUsage(5, -1, 4, AiTokenUsageSource.PROVIDER_REPORTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("outputTokens must not be negative");
    }

    @Test
    void rejectsNegativeTotalTokens() {
        assertThatThrownBy(() -> new AiTokenUsage(5, 5, -1, AiTokenUsageSource.PROVIDER_REPORTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("totalTokens must not be negative");
    }

    @Test
    void rejectsNullSource() {
        assertThatThrownBy(() -> new AiTokenUsage(5, 5, 10, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("source must not be null");
    }

    @Test
    void rejectsTotalLessThanInputPlusOutput() {
        assertThatThrownBy(() -> new AiTokenUsage(5, 5, 9, AiTokenUsageSource.PROVIDER_REPORTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("totalTokens must be greater than or equal to inputTokens + outputTokens");
    }

    @Test
    void allowsProviderReportedTotalGreaterThanInputPlusOutput() {
        AiTokenUsage usage = AiTokenUsage.providerReported(100, 20, 150);

        assertThat(usage.inputTokens()).isEqualTo(100);
        assertThat(usage.outputTokens()).isEqualTo(20);
        assertThat(usage.totalTokens()).isEqualTo(150);
        assertThat(usage.source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }

    @Test
    void estimatedFactoryUsesInputPlusOutputAsTotalAndEstimatedSource() {
        AiTokenUsage usage = AiTokenUsage.estimated(10, 20);

        assertThat(usage.inputTokens()).isEqualTo(10);
        assertThat(usage.outputTokens()).isEqualTo(20);
        assertThat(usage.totalTokens()).isEqualTo(30);
        assertThat(usage.source()).isEqualTo(AiTokenUsageSource.ESTIMATED);
    }

    @Test
    void missingFactoryUsesZeroCountsAndMissingSource() {
        AiTokenUsage usage = AiTokenUsage.missing();

        assertThat(usage.inputTokens()).isZero();
        assertThat(usage.outputTokens()).isZero();
        assertThat(usage.totalTokens()).isZero();
        assertThat(usage.source()).isEqualTo(AiTokenUsageSource.MISSING);
    }

    @Test
    void missingSourceRejectsNonZeroCounts() {
        assertThatThrownBy(() -> new AiTokenUsage(1, 0, 1, AiTokenUsageSource.MISSING))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("missing token usage must have zero token counts");
    }

    @Test
    void mixedFactoryUsesMixedSource() {
        AiTokenUsage usage = AiTokenUsage.mixed(10, 20, 35);

        assertThat(usage.inputTokens()).isEqualTo(10);
        assertThat(usage.outputTokens()).isEqualTo(20);
        assertThat(usage.totalTokens()).isEqualTo(35);
        assertThat(usage.source()).isEqualTo(AiTokenUsageSource.MIXED);
    }

    @Test
    void legacyConstructorDefaultsToProviderReported() {
        AiTokenUsage usage = new AiTokenUsage(10, 20, 30);

        assertThat(usage.source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }
}
