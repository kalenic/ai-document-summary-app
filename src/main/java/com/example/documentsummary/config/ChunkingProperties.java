package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.processing.chunking")
public record ChunkingProperties(
        int maxTokensPerChunk,
        int overlapTokens
) {
}
