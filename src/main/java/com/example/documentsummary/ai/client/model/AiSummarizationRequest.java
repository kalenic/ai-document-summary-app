package com.example.documentsummary.ai.client.model;

import com.example.documentsummary.ai.plan.AiProcessingPlan;

import java.util.Objects;

public record AiSummarizationRequest(
        AiProcessingPlan processingPlan,
        AiTaskType taskType,
        String inputText,
        Integer chunkIndex,
        Integer totalChunks
) {
    public AiSummarizationRequest {
        processingPlan = Objects.requireNonNull(processingPlan, "processingPlan must not be null");
        taskType = Objects.requireNonNull(taskType, "taskType must not be null");
        inputText = Objects.requireNonNull(inputText, "inputText must not be null");

        if (inputText.isBlank()) {
            throw new IllegalArgumentException("inputText must not be blank");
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
