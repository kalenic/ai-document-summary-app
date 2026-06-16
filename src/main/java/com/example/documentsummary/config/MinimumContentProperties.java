package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.processing.minimum-content")
public record MinimumContentProperties(
        int minMeaningfulCharacters,
        int minSummarizableCharacters,
        int minWords,
        int minEstimatedTokens
) {
}
