package com.example.documentsummary.chunking.model;

import java.util.List;

public record ChunkingResult(
        List<DocumentChunk> chunks,
        int estimatedAiCallCount
) {
    public ChunkingResult {
        if (chunks == null) {
            throw new IllegalArgumentException("chunks must not be null");
        }

        chunks = List.copyOf(chunks);
        if (chunks.isEmpty()) {
            throw new IllegalArgumentException("chunks must not be empty");
        }
        if (estimatedAiCallCount <= 0) {
            throw new IllegalArgumentException("estimatedAiCallCount must be positive");
        }
    }
}
