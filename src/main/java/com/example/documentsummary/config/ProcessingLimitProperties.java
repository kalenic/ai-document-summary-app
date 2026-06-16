package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.processing.limits")
public record ProcessingLimitProperties(
        long maxFileSizeBytes,
        int maxPageCount,
        int maxMeaningfulCharacters,
        int maxEstimatedInputTokens,
        int maxChunks,
        int maxAiCallsPerJob,
        Duration maxProcessingDuration
) {
}

