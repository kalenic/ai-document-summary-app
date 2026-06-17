package com.example.documentsummary.ai.summary.usage;

import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class AiTokenUsageAccumulator {

    private int inputTokens;
    private int outputTokens;
    private int totalTokens;
    private final List<AiTokenUsageSource> sources = new ArrayList<>();

    public void add(AiTokenUsage usage) {
        AiTokenUsage nonNullUsage = Objects.requireNonNull(usage, "usage must not be null");

        inputTokens = Math.addExact(inputTokens, nonNullUsage.inputTokens());
        outputTokens = Math.addExact(outputTokens, nonNullUsage.outputTokens());
        totalTokens = Math.addExact(totalTokens, nonNullUsage.totalTokens());
        sources.add(nonNullUsage.source());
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
