package com.example.documentsummary.processing.token;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApproximateTokenEstimatorTest {

    private final ApproximateTokenEstimator estimator = new ApproximateTokenEstimator();

    @Test
    void nullReturnsZero() {
        assertThat(estimator.estimate(null).estimatedInputTokens()).isZero();
    }

    @Test
    void blankReturnsZero() {
        assertThat(estimator.estimate("   ").estimatedInputTokens()).isZero();
    }

    @Test
    void fourCharactersReturnsOneToken() {
        assertThat(estimator.estimate("abcd").estimatedInputTokens()).isEqualTo(1);
    }

    @Test
    void fiveCharactersReturnsTwoTokens() {
        assertThat(estimator.estimate("abcde").estimatedInputTokens()).isEqualTo(2);
    }

    @Test
    void usesCeilOfLengthDividedByFour() {
        assertThat(estimator.estimate("1234567890").estimatedInputTokens()).isEqualTo(3);
    }
}
