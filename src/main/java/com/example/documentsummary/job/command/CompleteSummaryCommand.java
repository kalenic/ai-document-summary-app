package com.example.documentsummary.job.command;

import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;

public record CompleteSummaryCommand(
        String summaryText,
        AiSummaryMode selectedMode,
        AiProvider selectedProvider,
        String selectedModel,
        ContentMetrics contentMetrics,
        TokenEstimate tokenEstimate,
        int chunkCount,
        int aiCallCount,
        int estimatedOutputTokens,
        AiTokenUsage aiTokenUsage
) {
    public CompleteSummaryCommand {
        if (summaryText == null) {
            throw new IllegalArgumentException("summaryText must not be null");
        }
        if (selectedMode == null) {
            throw new IllegalArgumentException("selectedMode must not be null");
        }
        if (selectedProvider == null) {
            throw new IllegalArgumentException("selectedProvider must not be null");
        }
        if (selectedModel == null) {
            throw new IllegalArgumentException("selectedModel must not be null");
        }
        if (contentMetrics == null) {
            throw new IllegalArgumentException("contentMetrics must not be null");
        }
        if (tokenEstimate == null) {
            throw new IllegalArgumentException("tokenEstimate must not be null");
        }
        if (aiTokenUsage == null) {
            throw new IllegalArgumentException("aiTokenUsage must not be null");
        }

        summaryText = summaryText.trim();
        selectedModel = selectedModel.trim();

        if (summaryText.isBlank()) {
            throw new IllegalArgumentException("summaryText must not be blank");
        }
        if (selectedModel.isBlank()) {
            throw new IllegalArgumentException("selectedModel must not be blank");
        }
        if (chunkCount <= 0) {
            throw new IllegalArgumentException("chunkCount must be positive");
        }
        if (aiCallCount <= 0) {
            throw new IllegalArgumentException("aiCallCount must be positive");
        }
        if (estimatedOutputTokens < 0) {
            throw new IllegalArgumentException("estimatedOutputTokens must not be negative");
        }
    }
}
