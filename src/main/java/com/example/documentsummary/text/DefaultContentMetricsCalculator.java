package com.example.documentsummary.text;

import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.text.model.NormalizedText;
import com.example.documentsummary.text.token.RoughTokenEstimator;
import org.springframework.stereotype.Service;

@Service
public class DefaultContentMetricsCalculator implements ContentMetricsCalculator {

    private final RoughTokenEstimator roughTokenEstimator;

    public DefaultContentMetricsCalculator(RoughTokenEstimator roughTokenEstimator) {
        this.roughTokenEstimator = roughTokenEstimator;
    }

    @Override
    public ContentMetrics calculate(NormalizedText normalizedText) {
        String text = normalizedText.value();
        int characterCount = text.length();
        int meaningfulCharacterCount = countMeaningfulCharacters(text);
        int wordCount = countWords(text);
        int estimatedTokens = roughTokenEstimator.estimate(text);

        return new ContentMetrics(
                characterCount,
                meaningfulCharacterCount,
                wordCount,
                estimatedTokens
        );
    }

    private int countMeaningfulCharacters(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetterOrDigit(text.charAt(i))) {
                count++;
            }
        }
        return count;
    }

    private int countWords(String text) {
        if (text.isBlank()) {
            return 0;
        }

        int count = 0;
        for (String token : text.split("\\s+")) {
            if (containsLetterOrDigit(token)) {
                count++;
            }
        }
        return count;
    }

    private boolean containsLetterOrDigit(String token) {
        for (int i = 0; i < token.length(); i++) {
            if (Character.isLetterOrDigit(token.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
