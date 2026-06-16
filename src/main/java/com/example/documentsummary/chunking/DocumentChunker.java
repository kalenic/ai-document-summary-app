package com.example.documentsummary.chunking;

import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.chunking.model.ChunkingResult;

public interface DocumentChunker {
    ChunkingResult chunk(String normalizedText, ChunkingPlan plan);
}
