package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.profile.AiProfileRepository;
import com.example.documentsummary.config.AiProperties;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiRuntimeConfigurationValidatorTest {

    @Test
    void fakeModePassesWhenNoRealProvidersEnabledAndFakeClientSupportsAllProviders() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(true, false, false, false),
                fakeAvailability(),
                List.of(fakeClient()),
                List.of(profile("standard", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatCode(validator::afterSingletonsInstantiated).doesNotThrowAnyException();
    }

    @Test
    void fakeModeFailsWhenAnyRealProviderEnabled() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(true, true, false, false),
                fakeAvailability(),
                List.of(fakeClient()),
                List.of(profile("standard", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fake AI is enabled, but real providers are also enabled")
                .hasMessageContaining("OPENAI");
    }

    @Test
    void fakeModeFailsWhenNoClientSupportsAllProviders() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(true, false, false, false),
                fakeAvailability(),
                List.of(providerClient(AiProvider.OPENAI)),
                List.of(profile("standard", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no FakeAiClient-like provider supports all AI providers");
    }

    @Test
    void realModeFailsWhenNoProviderAvailable() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, false, false, false),
                realAvailability(),
                List.of(providerClient(AiProvider.OPENAI)),
                List.of(profile("standard", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no real AI provider is enabled");
    }

    @Test
    void realModeFailsWhenEnabledProviderHasNoSupportingClient() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, true, false, false),
                realAvailability(AiProvider.OPENAI),
                List.of(providerClient(AiProvider.ANTHROPIC)),
                List.of(profile("standard", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OPENAI is enabled, but no AiClient bean supports it");
    }

    @Test
    void realModeFailsWhenNoRuntimeEligibleProfileExists() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, true, false, false),
                realAvailability(AiProvider.OPENAI),
                List.of(providerClient(AiProvider.OPENAI)),
                List.of(profile("gemini-only", AiProvider.GOOGLE_GEMINI, "gemini-3.5-flash", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no enabled AI profile is usable with the currently enabled providers");
    }

    @Test
    void realModeFailsWhenRuntimeEligibleProfileContainsPlaceholderInProfileId() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, true, false, false),
                realAvailability(AiProvider.OPENAI),
                List.of(providerClient(AiProvider.OPENAI)),
                List.of(profile("enterprise-placeholder", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder AI profiles are enabled in real-provider mode")
                .hasMessageContaining("enterprise-placeholder");
    }

    @Test
    void realModeFailsWhenRuntimeEligibleProfileContainsPlaceholderInModel() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, false, false, true),
                realAvailability(AiProvider.GOOGLE_GEMINI),
                List.of(providerClient(AiProvider.GOOGLE_GEMINI)),
                List.of(profile("enterprise-long", AiProvider.GOOGLE_GEMINI, "enterprise-placeholder-model", true))
        );

        assertThatThrownBy(validator::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder AI profiles are enabled in real-provider mode")
                .hasMessageContaining("enterprise-long");
    }

    @Test
    void realModePassesWhenProviderClientAndRuntimeEligibleProfileExist() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, true, false, false),
                realAvailability(AiProvider.OPENAI),
                List.of(providerClient(AiProvider.OPENAI)),
                List.of(profile("standard-openai", AiProvider.OPENAI, "gpt-4o-mini", true))
        );

        assertThatCode(validator::afterSingletonsInstantiated).doesNotThrowAnyException();
    }

    @Test
    void realAnthropicProfilePassesWhenAnthropicEnabledFakeDisabledAndRuntimeEligibleProfileExists() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, false, true, false),
                realAvailability(AiProvider.ANTHROPIC),
                List.of(providerClient(AiProvider.ANTHROPIC)),
                List.of(profile("standard-anthropic-claude-sonnet-4-6", AiProvider.ANTHROPIC, "claude-sonnet-4-6", true))
        );

        assertThatCode(validator::afterSingletonsInstantiated).doesNotThrowAnyException();
    }

    @Test
    void realGeminiProfilePassesWhenGeminiEnabledFakeDisabledAndRuntimeEligibleProfileExists() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, false, false, true),
                realAvailability(AiProvider.GOOGLE_GEMINI),
                List.of(providerClient(AiProvider.GOOGLE_GEMINI)),
                List.of(profile("standard-gemini-flash", AiProvider.GOOGLE_GEMINI, "gemini-3.5-flash", true))
        );

        assertThatCode(validator::afterSingletonsInstantiated).doesNotThrowAnyException();
    }

    @Test
    void realModeIgnoresPlaceholderProfileForDisabledProvider() {
        AiRuntimeConfigurationValidator validator = validator(
                properties(false, true, false, false),
                realAvailability(AiProvider.OPENAI),
                List.of(providerClient(AiProvider.OPENAI)),
                List.of(
                        profile("standard-openai", AiProvider.OPENAI, "gpt-4o-mini", true),
                        profile("enterprise-long-google-placeholder", AiProvider.GOOGLE_GEMINI, "enterprise-placeholder-model", true)
                )
        );

        assertThatCode(validator::afterSingletonsInstantiated).doesNotThrowAnyException();
    }

    private static AiRuntimeConfigurationValidator validator(
            AiProperties properties,
            AiProviderAvailabilityService availabilityService,
            List<AiClient> clients,
            List<AiProfile> profiles
    ) {
        return new AiRuntimeConfigurationValidator(
                properties,
                availabilityService,
                new StubProfileRepository(profiles),
                clients
        );
    }

    private static AiProperties properties(
            boolean fakeEnabled,
            boolean openAiEnabled,
            boolean anthropicEnabled,
            boolean geminiEnabled
    ) {
        return new AiProperties(
                new AiProperties.Fake(fakeEnabled),
                new AiProperties.Providers(
                        new AiProperties.OpenAi(
                                openAiEnabled,
                                "",
                                URI.create("https://api.openai.com"),
                                Duration.ofSeconds(60)
                        ),
                        new AiProperties.Anthropic(
                                anthropicEnabled,
                                "",
                                URI.create("https://api.anthropic.com"),
                                Duration.ofSeconds(60),
                                "2023-06-01"
                        ),
                        new AiProperties.Gemini(
                                geminiEnabled,
                                "",
                                URI.create("https://generativelanguage.googleapis.com"),
                                Duration.ofSeconds(60)
                        )
                ),
                new AiProperties.ModeSelection(50_000, 150_000),
                List.of()
        );
    }

    private static AiProviderAvailabilityService fakeAvailability() {
        return new AiProviderAvailabilityService() {
            @Override
            public AiRuntimeMode runtimeMode() {
                return AiRuntimeMode.FAKE;
            }

            @Override
            public boolean isProviderAvailable(AiProvider provider) {
                return provider != null;
            }

            @Override
            public Set<AiProvider> availableProviders() {
                return EnumSet.allOf(AiProvider.class);
            }
        };
    }

    private static AiProviderAvailabilityService realAvailability(AiProvider... providers) {
        Set<AiProvider> available = Set.of(providers);

        return new AiProviderAvailabilityService() {
            @Override
            public AiRuntimeMode runtimeMode() {
                return AiRuntimeMode.REAL;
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

    private static AiClient fakeClient() {
        return new AiClient() {
            @Override
            public boolean supports(AiProvider provider) {
                return provider != null;
            }

            @Override
            public AiSummarizationResponse summarize(AiSummarizationRequest request) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static AiClient providerClient(AiProvider provider) {
        return new AiClient() {
            @Override
            public boolean supports(AiProvider requestedProvider) {
                return requestedProvider == provider;
            }

            @Override
            public AiSummarizationResponse summarize(AiSummarizationRequest request) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static AiProfile profile(String profileId, AiProvider provider, String model, boolean enabled) {
        return new AiProfile(
                profileId,
                AiSummaryMode.STANDARD,
                provider,
                model,
                120_000,
                2_000,
                12_000,
                300,
                1,
                enabled
        );
    }

    private static final class StubProfileRepository implements AiProfileRepository {
        private final List<AiProfile> profiles;

        private StubProfileRepository(List<AiProfile> profiles) {
            this.profiles = List.copyOf(profiles);
        }

        @Override
        public List<AiProfile> findEnabledProfiles() {
            return profiles.stream().filter(AiProfile::enabled).toList();
        }

        @Override
        public List<AiProfile> findEnabledProfilesByMode(AiSummaryMode mode) {
            return profiles.stream()
                    .filter(AiProfile::enabled)
                    .filter(profile -> profile.mode() == mode)
                    .toList();
        }
    }
}
