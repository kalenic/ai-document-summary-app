package com.example.documentsummary.job.command;

import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;

import java.util.Objects;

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
        summaryText = Objects.requireNonNull(summaryText, "summaryText must not be null").trim();
        selectedMode = Objects.requireNonNull(selectedMode, "selectedMode must not be null");
        selectedProvider = Objects.requireNonNull(selectedProvider, "selectedProvider must not be null");
        selectedModel = Objects.requireNonNull(selectedModel, "selectedModel must not be null").trim();
        contentMetrics = Objects.requireNonNull(contentMetrics, "contentMetrics must not be null");
        tokenEstimate = Objects.requireNonNull(tokenEstimate, "tokenEstimate must not be null");
        aiTokenUsage = Objects.requireNonNull(aiTokenUsage, "aiTokenUsage must not be null");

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
