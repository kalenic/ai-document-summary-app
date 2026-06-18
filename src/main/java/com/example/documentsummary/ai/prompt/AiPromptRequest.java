package com.example.documentsummary.ai.prompt;

import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.plan.AiProcessingPlan;

public record AiPromptRequest(
        AiProcessingPlan processingPlan,
        AiTaskType taskType,
        String sourceText,
        Integer chunkIndex,
        Integer totalChunks
) {
    public AiPromptRequest {
        if (processingPlan == null) {
            throw new IllegalArgumentException("processingPlan must not be null");
        }
        if (taskType == null) {
            throw new IllegalArgumentException("taskType must not be null");
        }
        if (sourceText == null) {
            throw new IllegalArgumentException("sourceText must not be null");
        }

        if (sourceText.isBlank()) {
            throw new IllegalArgumentException("sourceText must not be blank");
        }

        if (taskType == AiTaskType.CHUNK_SUMMARY) {
            if (chunkIndex == null) {
                throw new IllegalArgumentException("chunkIndex must not be null for CHUNK_SUMMARY");
            }
            if (totalChunks == null) {
                throw new IllegalArgumentException("totalChunks must not be null for CHUNK_SUMMARY");
            }

            if (chunkIndex < 0) {
                throw new IllegalArgumentException("chunkIndex must not be negative");
            }
            if (totalChunks <= 0) {
                throw new IllegalArgumentException("totalChunks must be positive");
            }
            if (chunkIndex >= totalChunks) {
                throw new IllegalArgumentException("chunkIndex must be smaller than totalChunks");
            }
        }

        if (taskType != AiTaskType.CHUNK_SUMMARY) {
            chunkIndex = null;
            totalChunks = null;
        }
    }
}
