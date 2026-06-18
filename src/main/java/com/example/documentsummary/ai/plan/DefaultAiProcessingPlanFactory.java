package com.example.documentsummary.ai.plan;

import com.example.documentsummary.ai.exception.AiProfileUnavailableException;
import com.example.documentsummary.ai.exception.DocumentTooLargeForAiProfileException;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.profile.AiProfileRepository;
import com.example.documentsummary.ai.provider.AiProviderAvailabilityService;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.config.AiProperties;
import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.job.model.AiSelectionType;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DefaultAiProcessingPlanFactory implements AiProcessingPlanFactory {

    private final AiProperties aiProperties;
    private final ProcessingLimitProperties processingLimitProperties;
    private final AiProfileRepository aiProfileRepository;
    private final AiProviderAvailabilityService providerAvailabilityService;

    public DefaultAiProcessingPlanFactory(
            AiProperties aiProperties,
            ProcessingLimitProperties processingLimitProperties,
            AiProfileRepository aiProfileRepository,
            AiProviderAvailabilityService providerAvailabilityService
    ) {
        this.aiProperties = aiProperties;
        this.processingLimitProperties = processingLimitProperties;
        this.aiProfileRepository = aiProfileRepository;
        this.providerAvailabilityService = providerAvailabilityService;
    }

    @Override
    public AiProcessingPlan createPlan(AiPlanningInput input) {
        int estimatedTokens = input.tokenEstimate().estimatedInputTokens();
        List<AiSummaryMode> candidateModes = resolveCandidateModes(input.selectionType(), input.requestedMode(), estimatedTokens);

        boolean hasEnabledProfilesInCandidates = false;
        for (AiSummaryMode candidateMode : candidateModes) {
            List<AiProfile> enabledProfiles = aiProfileRepository.findEnabledProfilesByMode(candidateMode).stream()
                    .filter(profile -> providerAvailabilityService.isProviderAvailable(profile.provider()))
                    .toList();
            if (enabledProfiles.isEmpty()) {
                continue;
            }
            hasEnabledProfilesInCandidates = true;

            for (AiProfile profile : enabledProfiles) {
                if (profile.maxInputTokens() < estimatedTokens) {
                    continue;
                }
                ChunkingPlan chunkingPlan = new ChunkingPlan(
                        profile.maxTokensPerChunk(),
                        profile.chunkOverlapTokens(),
                        processingLimitProperties.maxChunks(),
                        processingLimitProperties.maxAiCallsPerJob()
                );
                return new AiProcessingPlan(profile.mode(), input.selectionType(), profile, chunkingPlan);
            }
        }

        if (!hasEnabledProfilesInCandidates) {
            throw new AiProfileUnavailableException("No enabled profile exists for candidate modes " + candidateModes);
        }
        throw new DocumentTooLargeForAiProfileException(
                "No enabled profile can handle estimated input tokens " + estimatedTokens + " for candidate modes " + candidateModes
        );
    }

    private List<AiSummaryMode> resolveCandidateModes(
            AiSelectionType selectionType,
            AiSummaryMode requestedMode,
            int estimatedTokens
    ) {
        if (selectionType == AiSelectionType.MANUAL) {
            if (requestedMode == null) {
                throw new IllegalArgumentException("requestedMode must not be null for MANUAL selection");
            }
            return List.of(requestedMode);
        }

        AiProperties.ModeSelection modeSelection = aiProperties.modeSelection();

        if (estimatedTokens <= modeSelection.standardAutoMaxTokens()) {
            return List.of(AiSummaryMode.STANDARD, AiSummaryMode.DEEP_ANALYSIS, AiSummaryMode.ENTERPRISE_LONG);
        }
        if (estimatedTokens <= modeSelection.deepAnalysisAutoMaxTokens()) {
            return List.of(AiSummaryMode.DEEP_ANALYSIS, AiSummaryMode.ENTERPRISE_LONG);
        }
        return List.of(AiSummaryMode.ENTERPRISE_LONG);
    }
}
