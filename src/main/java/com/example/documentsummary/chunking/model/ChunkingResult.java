package com.example.documentsummary.chunking.model;

import java.util.List;
import java.util.Objects;

public record ChunkingResult(
        List<DocumentChunk> chunks,
        int estimatedAiCallCount
) {
    public ChunkingResult {
        chunks = List.copyOf(Objects.requireNonNull(chunks, "chunks must not be null"));
        if (chunks.isEmpty()) {
            throw new IllegalArgumentException("chunks must not be empty");
        }
        if (estimatedAiCallCount <= 0) {
            throw new IllegalArgumentException("estimatedAiCallCount must be positive");
        }
    }
}
