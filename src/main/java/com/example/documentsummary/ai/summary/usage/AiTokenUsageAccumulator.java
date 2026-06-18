package com.example.documentsummary.ai.summary.usage;

import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;

import java.util.ArrayList;
import java.util.List;

public class AiTokenUsageAccumulator {

    private int inputTokens;
    private int outputTokens;
    private int totalTokens;
    private final List<AiTokenUsageSource> sources = new ArrayList<>();

    public void add(AiTokenUsage usage) {
        if (usage == null) {
            throw new IllegalArgumentException("usage must not be null");
        }

        inputTokens = Math.addExact(inputTokens, usage.inputTokens());
        outputTokens = Math.addExact(outputTokens, usage.outputTokens());
        totalTokens = Math.addExact(totalTokens, usage.totalTokens());
        sources.add(usage.source());
    }

    public AiTokenUsage toUsage() {
        if (sources.isEmpty()) {
            return AiTokenUsage.missing();
        }

        AiTokenUsageSource aggregateSource = aggregateSource();

        if (aggregateSource == AiTokenUsageSource.MISSING) {
            return AiTokenUsage.missing();
        }

        if (aggregateSource == AiTokenUsageSource.ESTIMATED) {
            return AiTokenUsage.estimated(inputTokens, outputTokens);
        }

        if (aggregateSource == AiTokenUsageSource.PROVIDER_REPORTED) {
            return AiTokenUsage.providerReported(inputTokens, outputTokens, totalTokens);
        }

        return AiTokenUsage.mixed(inputTokens, outputTokens, totalTokens);
    }

    private AiTokenUsageSource aggregateSource() {
        AiTokenUsageSource first = sources.getFirst();

        boolean allSame = sources.stream().allMatch(first::equals);
        if (allSame) {
            return first;
        }

        return AiTokenUsageSource.MIXED;
    }
}
