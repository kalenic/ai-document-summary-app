package com.example.documentsummary.job.command;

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
        int estimatedOutputTokens
) {
}

