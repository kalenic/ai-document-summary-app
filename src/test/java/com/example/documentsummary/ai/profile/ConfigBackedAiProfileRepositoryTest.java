package com.example.documentsummary.ai.profile;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.config.AiProperties;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigBackedAiProfileRepositoryTest {

    @Test
    void returnsOnlyEnabledProfiles() {
        ConfigBackedAiProfileRepository repository = new ConfigBackedAiProfileRepository(new AiProperties(
                fake(),
                providers(),
                modeSelection(),
                List.of(
                        profile("enabled", AiSummaryMode.STANDARD, 1, true),
                        profile("disabled", AiSummaryMode.STANDARD, 2, false)
                )
        ));

        assertThat(repository.findEnabledProfiles())
                .extracting(AiProfile::profileId)
                .containsExactly("enabled");
    }

    @Test
    void sortsByPriorityAscending() {
        ConfigBackedAiProfileRepository repository = new ConfigBackedAiProfileRepository(new AiProperties(
                fake(),
                providers(),
                modeSelection(),
                List.of(
                        profile("p3", AiSummaryMode.STANDARD, 3, true),
                        profile("p1", AiSummaryMode.STANDARD, 1, true),
                        profile("p2", AiSummaryMode.STANDARD, 2, true)
                )
        ));

        assertThat(repository.findEnabledProfiles())
                .extracting(AiProfile::profileId)
                .containsExactly("p1", "p2", "p3");
    }

    @Test
    void tieBreaksByProfileId() {
        ConfigBackedAiProfileRepository repository = new ConfigBackedAiProfileRepository(new AiProperties(
                fake(),
                providers(),
                modeSelection(),
                List.of(
                        profile("b", AiSummaryMode.STANDARD, 1, true),
                        profile("a", AiSummaryMode.STANDARD, 1, true)
                )
        ));

        assertThat(repository.findEnabledProfiles())
                .extracting(AiProfile::profileId)
                .containsExactly("a", "b");
    }

    @Test
    void filtersByMode() {
        ConfigBackedAiProfileRepository repository = new ConfigBackedAiProfileRepository(new AiProperties(
                fake(),
                providers(),
                modeSelection(),
                List.of(
                        profile("standard", AiSummaryMode.STANDARD, 1, true),
                        profile("deep", AiSummaryMode.DEEP_ANALYSIS, 1, true)
                )
        ));

        assertThat(repository.findEnabledProfilesByMode(AiSummaryMode.DEEP_ANALYSIS))
                .extracting(AiProfile::profileId)
                .containsExactly("deep");
    }

    @Test
    void rejectsNullMode() {
        ConfigBackedAiProfileRepository repository = new ConfigBackedAiProfileRepository(new AiProperties(
                fake(),
                providers(),
                modeSelection(),
                List.of(profile("standard", AiSummaryMode.STANDARD, 1, true))
        ));

        assertThatThrownBy(() -> repository.findEnabledProfilesByMode(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("mode must not be null");
    }

    @Test
    void returnsEmptyListWhenProfilesAreNull() {
        ConfigBackedAiProfileRepository repository = new ConfigBackedAiProfileRepository(new AiProperties(
                fake(),
                providers(),
                modeSelection(),
                null
        ));

        assertThat(repository.findEnabledProfiles()).isEmpty();
        assertThat(repository.findEnabledProfilesByMode(AiSummaryMode.STANDARD)).isEmpty();
    }

    private static AiProperties.ModeSelection modeSelection() {
        return new AiProperties.ModeSelection(50_000, 150_000);
    }

    private static AiProperties.Fake fake() {
        return new AiProperties.Fake(true);
    }

    private static AiProperties.Providers providers() {
        return new AiProperties.Providers(
                new AiProperties.OpenAi(
                        false,
                        "",
                        URI.create("https://api.openai.com"),
                        Duration.ofSeconds(60)
                ),
                new AiProperties.Anthropic(
                        false,
                        "",
                        URI.create("https://api.anthropic.com"),
                        Duration.ofSeconds(60),
                        "2023-06-01"
                ),
                new AiProperties.Gemini(
                        false,
                        "",
                        URI.create("https://generativelanguage.googleapis.com"),
                        Duration.ofSeconds(60)
                )
        );
    }

    private static AiProperties.Profile profile(
            String profileId,
            AiSummaryMode mode,
            int priority,
            boolean enabled
    ) {
        return new AiProperties.Profile(
                profileId,
                mode,
                AiProvider.OPENAI,
                "model-" + profileId,
                200_000,
                2_000,
                12_000,
                300,
                priority,
                enabled
        );
    }
}
