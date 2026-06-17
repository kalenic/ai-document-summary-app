package com.example.documentsummary.config;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        ModeSelection modeSelection,
        Fake fake,
        List<Profile> profiles
) {
    public record Fake(
            boolean enabled
    ) {
    }

    public record ModeSelection(
            int standardAutoMaxTokens,
            int deepAnalysisAutoMaxTokens
    ) {
    }

    public record Profile(
            String profileId,
            AiSummaryMode mode,
            AiProvider provider,
            String model,
            int maxInputTokens,
            int maxOutputTokens,
            int maxTokensPerChunk,
            int chunkOverlapTokens,
            int priority,
            boolean enabled
    ) {
    }
}
