package com.example.documentsummary.config;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        Fake fake,
        Providers providers,
        ModeSelection modeSelection,
        List<Profile> profiles
) {
    public record Fake(
            boolean enabled
    ) {
    }

    public record Providers(
            OpenAi openai,
            Anthropic anthropic,
            Gemini gemini
    ) {
    }

    public record OpenAi(
            boolean enabled,
            String apiKey,
            URI baseUrl,
            Duration timeout
    ) {
    }

    public record Anthropic(
            boolean enabled,
            String apiKey,
            URI baseUrl,
            Duration timeout,
            String anthropicVersion
    ) {
    }

    public record Gemini(
            boolean enabled,
            String apiKey,
            URI baseUrl,
            Duration timeout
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
