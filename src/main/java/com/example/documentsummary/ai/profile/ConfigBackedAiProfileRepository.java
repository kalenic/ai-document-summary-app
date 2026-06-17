package com.example.documentsummary.ai.profile;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.config.AiProperties;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Component
public class ConfigBackedAiProfileRepository implements AiProfileRepository {

    private static final Comparator<AiProfile> AI_PROFILE_ORDER =
            Comparator.comparingInt(AiProfile::priority)
                    .thenComparing(AiProfile::profileId);

    private final List<AiProfile> profiles;

    public ConfigBackedAiProfileRepository(AiProperties properties) {
        Objects.requireNonNull(properties, "properties must not be null");

        List<AiProperties.Profile> configuredProfiles =
                properties.profiles() == null ? List.of() : properties.profiles();

        this.profiles = configuredProfiles.stream()
                .map(profile -> new AiProfile(
                        profile.profileId(),
                        profile.mode(),
                        profile.provider(),
                        profile.model(),
                        profile.maxInputTokens(),
                        profile.maxOutputTokens(),
                        profile.maxTokensPerChunk(),
                        profile.chunkOverlapTokens(),
                        profile.priority(),
                        profile.enabled()
                ))
                .toList();
    }

    @Override
    public List<AiProfile> findEnabledProfiles() {
        return profiles.stream()
                .filter(AiProfile::enabled)
                .sorted(AI_PROFILE_ORDER)
                .toList();
    }

    @Override
    public List<AiProfile> findEnabledProfilesByMode(AiSummaryMode mode) {
        AiSummaryMode nonNullMode = Objects.requireNonNull(mode, "mode must not be null");

        return profiles.stream()
                .filter(AiProfile::enabled)
                .filter(profile -> profile.mode() == nonNullMode)
                .sorted(AI_PROFILE_ORDER)
                .toList();
    }
}
