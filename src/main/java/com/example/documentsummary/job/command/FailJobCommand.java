package com.example.documentsummary.job.command;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.job.model.SummaryJobErrorCode;

public record FailJobCommand(
        SummaryJobErrorCode errorCode,
        String safeErrorMessage,
        ContentMetrics contentMetrics,
        TokenEstimate tokenEstimate,
        Integer chunkCount,
        Integer aiCallCount,
        AiSummaryMode selectedMode,
        AiProvider selectedProvider,
        String selectedModel
) {
    public FailJobCommand {
        if (errorCode == null) {
            throw new IllegalArgumentException("errorCode must not be null");
        }
        if (safeErrorMessage == null || safeErrorMessage.isBlank()) {
            throw new IllegalArgumentException("safeErrorMessage must not be blank");
        }
    }
}
