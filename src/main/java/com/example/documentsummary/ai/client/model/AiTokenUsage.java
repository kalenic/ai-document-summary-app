package com.example.documentsummary.ai.client.model;

public record AiTokenUsage(
        int inputTokens,
        int outputTokens,
        int totalTokens,
        AiTokenUsageSource source
) {
    public AiTokenUsage(int inputTokens, int outputTokens, int totalTokens) {
        this(inputTokens, outputTokens, totalTokens, AiTokenUsageSource.PROVIDER_REPORTED);
    }

    public AiTokenUsage {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }

        if (inputTokens < 0) {
            throw new IllegalArgumentException("inputTokens must not be negative");
        }
        if (outputTokens < 0) {
            throw new IllegalArgumentException("outputTokens must not be negative");
        }
        if (totalTokens < 0) {
            throw new IllegalArgumentException("totalTokens must not be negative");
        }

        int minimumTotal = inputTokens + outputTokens;
        if (totalTokens < minimumTotal) {
            throw new IllegalArgumentException("totalTokens must be greater than or equal to inputTokens + outputTokens");
        }

        if (source == AiTokenUsageSource.ESTIMATED && totalTokens != minimumTotal) {
            throw new IllegalArgumentException("estimated totalTokens must equal inputTokens + outputTokens");
        }

        if (source == AiTokenUsageSource.MISSING
                && (inputTokens != 0 || outputTokens != 0 || totalTokens != 0)) {
            throw new IllegalArgumentException("missing token usage must have zero token counts");
        }
    }

    public static AiTokenUsage providerReported(int inputTokens, int outputTokens, int totalTokens) {
        int safeTotal = Math.max(totalTokens, inputTokens + outputTokens);
        return new AiTokenUsage(inputTokens, outputTokens, safeTotal, AiTokenUsageSource.PROVIDER_REPORTED);
    }

    public static AiTokenUsage estimated(int inputTokens, int outputTokens) {
        return new AiTokenUsage(
                inputTokens,
                outputTokens,
                inputTokens + outputTokens,
                AiTokenUsageSource.ESTIMATED
        );
    }

    public static AiTokenUsage missing() {
        return new AiTokenUsage(0, 0, 0, AiTokenUsageSource.MISSING);
    }

    public static AiTokenUsage mixed(int inputTokens, int outputTokens, int totalTokens) {
        int safeTotal = Math.max(totalTokens, inputTokens + outputTokens);
        return new AiTokenUsage(inputTokens, outputTokens, safeTotal, AiTokenUsageSource.MIXED);
    }
}
