package com.example.documentsummary.text.model;

public record ContentMetrics(
        int characterCount,
        int meaningfulCharacterCount,
        int wordCount,
        int estimatedTokens
) {}

