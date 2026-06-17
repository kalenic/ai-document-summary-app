package com.example.documentsummary.ai.prompt;

import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.plan.AiProcessingPlan;

import java.util.Objects;

public record AiPromptRequest(
        AiProcessingPlan processingPlan,
        AiTaskType taskType,
        String sourceText,
        Integer chunkIndex,
        Integer totalChunks
) {
    public AiPromptRequest {
        processingPlan = Objects.requireNonNull(processingPlan, "processingPlan must not be null");
        taskType = Objects.requireNonNull(taskType, "taskType must not be null");
        sourceText = Objects.requireNonNull(sourceText, "sourceText must not be null");

        if (sourceText.isBlank()) {
            throw new IllegalArgumentException("sourceText must not be blank");
        }

        if (taskType == AiTaskType.CHUNK_SUMMARY) {
            chunkIndex = Objects.requireNonNull(chunkIndex, "chunkIndex must not be null for CHUNK_SUMMARY");
            totalChunks = Objects.requireNonNull(totalChunks, "totalChunks must not be null for CHUNK_SUMMARY");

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
