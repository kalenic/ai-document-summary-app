package com.example.documentsummary.text;

import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.text.model.NormalizedText;
import com.example.documentsummary.text.token.CharacterBasedRoughTokenEstimator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultContentMetricsCalculatorTest {

    private final DefaultContentMetricsCalculator calculator =
            new DefaultContentMetricsCalculator(new CharacterBasedRoughTokenEstimator());

    @Test
    void emptyTextProducesZeroMetrics() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText(""));

        assertThat(metrics.characterCount()).isZero();
        assertThat(metrics.meaningfulCharacterCount()).isZero();
        assertThat(metrics.wordCount()).isZero();
        assertThat(metrics.estimatedTokens()).isZero();
    }

    @Test
    void calculatesCharacterCount() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText("hello"));

        assertThat(metrics.characterCount()).isEqualTo(5);
    }

    @Test
    void calculatesMeaningfulCharacterCount() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText("hello!!! 123"));

        assertThat(metrics.meaningfulCharacterCount()).isEqualTo(8);
    }

    @Test
    void countsUnicodeLettersAndDigits() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText("café 2026"));

        assertThat(metrics.meaningfulCharacterCount()).isEqualTo(8);
        assertThat(metrics.wordCount()).isEqualTo(2);
    }

    @Test
    void calculatesWordCount() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText("one two three"));

        assertThat(metrics.wordCount()).isEqualTo(3);
    }

    @Test
    void ignoresPunctuationOnlyTokensForWordCount() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText("hello ... world"));

        assertThat(metrics.wordCount()).isEqualTo(2);
    }

    @Test
    void estimatesTokensUsingCharacterBasedEstimator() {
        ContentMetrics metrics = calculator.calculate(new NormalizedText("12345678901234567890"));

        assertThat(metrics.estimatedTokens()).isEqualTo(5);
    }
}
