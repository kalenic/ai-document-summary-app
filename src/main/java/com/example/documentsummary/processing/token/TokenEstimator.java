package com.example.documentsummary.processing.token;

public interface TokenEstimator {
    TokenEstimate estimate(String normalizedText);
}
