package com.example.documentsummary.processing.token;

import org.springframework.stereotype.Component;

@Component
public class ApproximateTokenEstimator implements TokenEstimator {

    @Override
    public TokenEstimate estimate(String normalizedText) {
        if (normalizedText == null || normalizedText.isBlank()) {
            return new TokenEstimate(0);
        }

        return new TokenEstimate((int) Math.ceil(normalizedText.length() / 4.0));
    }
}
