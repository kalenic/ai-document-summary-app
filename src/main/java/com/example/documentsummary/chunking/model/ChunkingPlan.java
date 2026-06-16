package com.example.documentsummary.chunking.model;

public record ChunkingPlan(
        int maxTokensPerChunk,
        int overlapTokens,
        int maxChunks,
        int maxAiCallsPerJob
) {
    public ChunkingPlan {
        if (maxTokensPerChunk <= 0) {
            throw new IllegalArgumentException("maxTokensPerChunk must be positive");
        }
        if (overlapTokens < 0) {
            throw new IllegalArgumentException("overlapTokens must not be negative");
        }
        if (overlapTokens >= maxTokensPerChunk) {
            throw new IllegalArgumentException("overlapTokens must be smaller than maxTokensPerChunk");
        }
        if (maxChunks <= 0) {
            throw new IllegalArgumentException("maxChunks must be positive");
        }
        if (maxAiCallsPerJob <= 0) {
            throw new IllegalArgumentException("maxAiCallsPerJob must be positive");
        }
    }
}
