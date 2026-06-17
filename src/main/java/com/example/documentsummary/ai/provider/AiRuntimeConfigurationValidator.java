package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.profile.AiProfileRepository;
import com.example.documentsummary.config.AiProperties;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Component
public class AiRuntimeConfigurationValidator implements SmartInitializingSingleton {

    private final AiProperties aiProperties;
    private final AiProviderAvailabilityService availabilityService;
    private final AiProfileRepository profileRepository;
    private final List<AiClient> aiClients;

    public AiRuntimeConfigurationValidator(
            AiProperties aiProperties,
            AiProviderAvailabilityService availabilityService,
            AiProfileRepository profileRepository,
            List<AiClient> aiClients
    ) {
        this.aiProperties = Objects.requireNonNull(aiProperties, "aiProperties must not be null");
        this.availabilityService = Objects.requireNonNull(
                availabilityService,
                "availabilityService must not be null"
        );
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository must not be null");
        this.aiClients = List.copyOf(Objects.requireNonNull(aiClients, "aiClients must not be null"));
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (availabilityService.runtimeMode() == AiRuntimeMode.FAKE) {
            validateFakeMode();
        } else {
            validateRealMode();
        }
    }

    private void validateFakeMode() {
        Set<AiProvider> enabledRealProviders = enabledRealProviders(aiProperties.providers());

        if (!enabledRealProviders.isEmpty()) {
            throw new IllegalStateException(
                    "Invalid AI configuration: fake AI is enabled, but real providers are also enabled: "
                            + enabledRealProviders
                            + ". Disable app.ai.fake.enabled or disable all real providers."
            );
        }

        boolean fakeClientRegistered = aiClients.stream()
                .anyMatch(this::supportsAllProviders);

        if (!fakeClientRegistered) {
            throw new IllegalStateException(
                    "Invalid AI configuration: fake AI is enabled, but no FakeAiClient-like provider supports all AI providers."
            );
        }
    }

    private void validateRealMode() {
        Set<AiProvider> availableProviders = availabilityService.availableProviders();

        if (availableProviders.isEmpty()) {
            throw new IllegalStateException(
                    "Invalid AI configuration: fake AI is disabled, but no real AI provider is enabled."
            );
        }

        for (AiProvider provider : availableProviders) {
            boolean matchingClientExists = aiClients.stream()
                    .anyMatch(client -> client.supports(provider));

            if (!matchingClientExists) {
                throw new IllegalStateException(
                        "Invalid AI configuration: provider "
                                + provider
                                + " is enabled, but no AiClient bean supports it."
                );
            }
        }

        List<AiProfile> runtimeEligibleProfiles = profileRepository.findEnabledProfiles().stream()
                .filter(profile -> availabilityService.isProviderAvailable(profile.provider()))
                .toList();

        if (runtimeEligibleProfiles.isEmpty()) {
            throw new IllegalStateException(
                    "Invalid AI configuration: no enabled AI profile is usable with the currently enabled providers: "
                            + availableProviders
            );
        }

        List<String> placeholderProfiles = runtimeEligibleProfiles.stream()
                .filter(this::isPlaceholderProfile)
                .map(AiProfile::profileId)
                .toList();

        if (!placeholderProfiles.isEmpty()) {
            throw new IllegalStateException(
                    "Invalid AI configuration: placeholder AI profiles are enabled in real-provider mode: "
                            + placeholderProfiles
                            + ". Disable them or replace placeholder models with real provider models."
            );
        }
    }

    private boolean supportsAllProviders(AiClient client) {
        for (AiProvider provider : AiProvider.values()) {
            if (!client.supports(provider)) {
                return false;
            }
        }
        return true;
    }

    private boolean isPlaceholderProfile(AiProfile profile) {
        String profileId = profile.profileId();
        String model = profile.model();

        return containsPlaceholder(profileId) || containsPlaceholder(model);
    }

    private boolean containsPlaceholder(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("placeholder");
    }

    private Set<AiProvider> enabledRealProviders(AiProperties.Providers providers) {
        AiProperties.Providers nonNullProviders =
                Objects.requireNonNull(providers, "providers must not be null");

        EnumSet<AiProvider> enabledProviders = EnumSet.noneOf(AiProvider.class);

        if (nonNullProviders.openai() != null && nonNullProviders.openai().enabled()) {
            enabledProviders.add(AiProvider.OPENAI);
        }

        if (nonNullProviders.anthropic() != null && nonNullProviders.anthropic().enabled()) {
            enabledProviders.add(AiProvider.ANTHROPIC);
        }

        if (nonNullProviders.gemini() != null && nonNullProviders.gemini().enabled()) {
            enabledProviders.add(AiProvider.GOOGLE_GEMINI);
        }

        return Collections.unmodifiableSet(enabledProviders);
    }
}
