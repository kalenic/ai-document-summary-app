package com.example.documentsummary.ai.plan;

import com.example.documentsummary.ai.exception.AiProfileUnavailableException;
import com.example.documentsummary.ai.exception.DocumentTooLargeForAiProfileException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.profile.AiProfileRepository;
import com.example.documentsummary.ai.provider.AiProviderAvailabilityService;
import com.example.documentsummary.ai.provider.AiRuntimeMode;
import com.example.documentsummary.config.AiProperties;
import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.processing.token.TokenEstimate;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultAiProcessingPlanFactoryTest {

    private static final ContentMetrics METRICS = new ContentMetrics(1000, 800, 120, 160);

    @Test
    void manualStandardSelectsStandardOnly() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard", AiSummaryMode.STANDARD, 100_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.MANUAL, AiSummaryMode.STANDARD, 50_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.STANDARD);
    }

    @Test
    void manualDeepAnalysisSelectsDeepOnly() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("deep", AiSummaryMode.DEEP_ANALYSIS, 200_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.MANUAL, AiSummaryMode.DEEP_ANALYSIS, 100_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void manualEnterpriseLongSelectsEnterpriseOnly() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("enterprise", AiSummaryMode.ENTERPRISE_LONG, 300_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.MANUAL, AiSummaryMode.ENTERPRISE_LONG, 200_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.ENTERPRISE_LONG);
    }

    @Test
    void manualDoesNotEscalateToOtherMode() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard-small", AiSummaryMode.STANDARD, 50_000, 1, true),
                profile("deep-large", AiSummaryMode.DEEP_ANALYSIS, 200_000, 1, true)
        );

        assertThatThrownBy(() -> factory.createPlan(input(AiSelectionType.MANUAL, AiSummaryMode.STANDARD, 80_000)))
                .isInstanceOf(DocumentTooLargeForAiProfileException.class);
    }

    @Test
    void autoSmallDocumentPrefersStandard() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard", AiSummaryMode.STANDARD, 100_000, 1, true),
                profile("deep", AiSummaryMode.DEEP_ANALYSIS, 200_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 40_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.STANDARD);
    }

    @Test
    void autoSmallDocumentEscalatesToDeepWhenStandardProfileTooSmall() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard-small", AiSummaryMode.STANDARD, 20_000, 1, true),
                profile("deep-large", AiSummaryMode.DEEP_ANALYSIS, 120_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 40_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void autoMediumDocumentStartsAtDeepAnalysis() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard-large", AiSummaryMode.STANDARD, 200_000, 1, true),
                profile("deep-large", AiSummaryMode.DEEP_ANALYSIS, 200_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 80_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void autoLargeDocumentStartsAtEnterpriseLong() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("deep-large", AiSummaryMode.DEEP_ANALYSIS, 500_000, 1, true),
                profile("enterprise", AiSummaryMode.ENTERPRISE_LONG, 500_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 200_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.ENTERPRISE_LONG);
    }

    @Test
    void disabledProfilesAreIgnored() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard-disabled", AiSummaryMode.STANDARD, 100_000, 1, false),
                profile("deep-enabled", AiSummaryMode.DEEP_ANALYSIS, 200_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 40_000));

        assertThat(plan.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void lowestPriorityProfileWins() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("p2", AiSummaryMode.STANDARD, 100_000, 2, true),
                profile("p1", AiSummaryMode.STANDARD, 100_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 10_000));

        assertThat(plan.profile().profileId()).isEqualTo("p1");
    }

    @Test
    void samePriorityUsesProfileIdTieBreak() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("b", AiSummaryMode.STANDARD, 100_000, 1, true),
                profile("a", AiSummaryMode.STANDARD, 100_000, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 10_000));

        assertThat(plan.profile().profileId()).isEqualTo("a");
    }

    @Test
    void throwsAiProfileUnavailableWhenNoEnabledProfilesForCandidateModes() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard-disabled", AiSummaryMode.STANDARD, 100_000, 1, false),
                profile("deep-disabled", AiSummaryMode.DEEP_ANALYSIS, 100_000, 1, false)
        );

        assertThatThrownBy(() -> factory.createPlan(input(AiSelectionType.AUTO, null, 40_000)))
                .isInstanceOf(AiProfileUnavailableException.class);
    }

    @Test
    void throwsDocumentTooLargeWhenEnabledProfilesExistButAllTooSmall() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                profile("standard-small", AiSummaryMode.STANDARD, 10_000, 1, true),
                profile("deep-small", AiSummaryMode.DEEP_ANALYSIS, 20_000, 1, true),
                profile("enterprise-small", AiSummaryMode.ENTERPRISE_LONG, 30_000, 1, true)
        );

        assertThatThrownBy(() -> factory.createPlan(input(AiSelectionType.AUTO, null, 40_000)))
                .isInstanceOf(DocumentTooLargeForAiProfileException.class);
    }

    @Test
    void chunkingPlanIsDerivedFromSelectedProfileAndProcessingLimits() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                new AiProfile("selected", AiSummaryMode.STANDARD, AiProvider.OPENAI, "model", 100_000, 2000, 777, 55, 1, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 40_000));

        assertThat(plan.chunkingPlan().maxTokensPerChunk()).isEqualTo(777);
        assertThat(plan.chunkingPlan().overlapTokens()).isEqualTo(55);
        assertThat(plan.chunkingPlan().maxChunks()).isEqualTo(100);
        assertThat(plan.chunkingPlan().maxAiCallsPerJob()).isEqualTo(120);
    }

    @Test
    void autoSelectionIgnoresProfilesWhoseProviderIsUnavailable() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                availability(AiProvider.GOOGLE_GEMINI),
                profile("openai-standard", AiSummaryMode.STANDARD, AiProvider.OPENAI, 100_000, 1, true),
                profile("gemini-standard", AiSummaryMode.STANDARD, AiProvider.GOOGLE_GEMINI, 100_000, 2, true)
        );

        AiProcessingPlan plan = factory.createPlan(input(AiSelectionType.AUTO, null, 40_000));

        assertThat(plan.profile().profileId()).isEqualTo("gemini-standard");
        assertThat(plan.profile().provider()).isEqualTo(AiProvider.GOOGLE_GEMINI);
    }

    @Test
    void manualSelectionIgnoresProfilesWhoseProviderIsUnavailable() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                availability(AiProvider.ANTHROPIC),
                profile("openai-standard", AiSummaryMode.STANDARD, AiProvider.OPENAI, 100_000, 1, true)
        );

        assertThatThrownBy(() -> factory.createPlan(input(AiSelectionType.MANUAL, AiSummaryMode.STANDARD, 40_000)))
                .isInstanceOf(AiProfileUnavailableException.class);
    }

    @Test
    void throwsAiProfileUnavailableWhenOnlyMatchingModeProfilesUseUnavailableProviders() {
        DefaultAiProcessingPlanFactory factory = factoryWithProfiles(
                availability(AiProvider.ANTHROPIC),
                profile("openai-standard", AiSummaryMode.STANDARD, AiProvider.OPENAI, 100_000, 1, true),
                profile("openai-deep", AiSummaryMode.DEEP_ANALYSIS, AiProvider.OPENAI, 200_000, 1, true)
        );

        assertThatThrownBy(() -> factory.createPlan(input(AiSelectionType.AUTO, null, 40_000)))
                .isInstanceOf(AiProfileUnavailableException.class);
    }

    private static DefaultAiProcessingPlanFactory factoryWithProfiles(AiProfile... profiles) {
        return factoryWithProfiles(availability(AiProvider.values()), profiles);
    }

    private static DefaultAiProcessingPlanFactory factoryWithProfiles(
            AiProviderAvailabilityService availabilityService,
            AiProfile... profiles
    ) {
        AiProperties properties = new AiProperties(
                new AiProperties.Fake(false),
                new AiProperties.Providers(
                        new AiProperties.OpenAi(
                                false,
                                "",
                                java.net.URI.create("https://api.openai.com"),
                                Duration.ofSeconds(60)
                        ),
                        new AiProperties.Anthropic(
                                false,
                                "",
                                java.net.URI.create("https://api.anthropic.com"),
                                Duration.ofSeconds(60),
                                "2023-06-01"
                        ),
                        new AiProperties.Gemini(
                                false,
                                "",
                                java.net.URI.create("https://generativelanguage.googleapis.com"),
                                Duration.ofSeconds(60)
                        )
                ),
                new AiProperties.ModeSelection(50_000, 150_000),
                List.of()
        );
        ProcessingLimitProperties limits = new ProcessingLimitProperties(
                52_428_800L,
                500,
                1_000_000,
                250_000,
                100,
                120,
                Duration.ofMinutes(20)
        );
        return new DefaultAiProcessingPlanFactory(
                properties,
                limits,
                new InMemoryRepository(List.of(profiles)),
                availabilityService
        );
    }

    private static AiProviderAvailabilityService availability(AiProvider... providers) {
        Set<AiProvider> available = Set.copyOf(Arrays.asList(providers));

        return new AiProviderAvailabilityService() {
            @Override
            public AiRuntimeMode runtimeMode() {
                return available.size() == AiProvider.values().length ? AiRuntimeMode.FAKE : AiRuntimeMode.REAL;
            }

            @Override
            public boolean isProviderAvailable(AiProvider provider) {
                return available.contains(provider);
            }

            @Override
            public Set<AiProvider> availableProviders() {
                return available;
            }
        };
    }

    private static AiPlanningInput input(AiSelectionType selectionType, AiSummaryMode requestedMode, int estimatedInputTokens) {
        return new AiPlanningInput(requestedMode, selectionType, METRICS, new TokenEstimate(estimatedInputTokens));
    }

    private static AiProfile profile(
            String profileId,
            AiSummaryMode mode,
            int maxInputTokens,
            int priority,
            boolean enabled
    ) {
        return profile(profileId, mode, AiProvider.OPENAI, maxInputTokens, priority, enabled);
    }

    private static AiProfile profile(
            String profileId,
            AiSummaryMode mode,
            AiProvider provider,
            int maxInputTokens,
            int priority,
            boolean enabled
    ) {
        return new AiProfile(
                profileId,
                mode,
                provider,
                "model-" + profileId,
                maxInputTokens,
                2_000,
                12_000,
                300,
                priority,
                enabled
        );
    }

    private static final class InMemoryRepository implements AiProfileRepository {
        private static final Comparator<AiProfile> ORDER =
                Comparator.comparingInt(AiProfile::priority).thenComparing(AiProfile::profileId);

        private final List<AiProfile> profiles;

        private InMemoryRepository(List<AiProfile> profiles) {
            this.profiles = new ArrayList<>(profiles);
        }

        @Override
        public List<AiProfile> findEnabledProfiles() {
            return profiles.stream().filter(AiProfile::enabled).sorted(ORDER).toList();
        }

        @Override
        public List<AiProfile> findEnabledProfilesByMode(AiSummaryMode mode) {
            return profiles.stream()
                    .filter(AiProfile::enabled)
                    .filter(profile -> profile.mode() == mode)
                    .sorted(ORDER)
                    .toList();
        }
    }
}
