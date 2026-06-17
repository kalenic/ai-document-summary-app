package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.config.AiProperties;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigBackedAiProviderAvailabilityServiceTest {

    @Test
    void fakeModeMakesAllProvidersAvailable() {
        ConfigBackedAiProviderAvailabilityService service = new ConfigBackedAiProviderAvailabilityService(
                properties(true, false, false, false)
        );

        assertThat(service.runtimeMode()).isEqualTo(AiRuntimeMode.FAKE);
        assertThat(service.availableProviders()).containsExactlyInAnyOrder(AiProvider.values());
        assertThat(service.isProviderAvailable(AiProvider.OPENAI)).isTrue();
        assertThat(service.isProviderAvailable(AiProvider.ANTHROPIC)).isTrue();
        assertThat(service.isProviderAvailable(AiProvider.GOOGLE_GEMINI)).isTrue();
    }

    @Test
    void realModeWithOnlyOpenAiEnabledMakesOnlyOpenAiAvailable() {
        ConfigBackedAiProviderAvailabilityService service = new ConfigBackedAiProviderAvailabilityService(
                properties(false, true, false, false)
        );

        assertThat(service.runtimeMode()).isEqualTo(AiRuntimeMode.REAL);
        assertThat(service.availableProviders()).containsExactly(AiProvider.OPENAI);
        assertThat(service.isProviderAvailable(AiProvider.OPENAI)).isTrue();
        assertThat(service.isProviderAvailable(AiProvider.ANTHROPIC)).isFalse();
        assertThat(service.isProviderAvailable(AiProvider.GOOGLE_GEMINI)).isFalse();
    }

    @Test
    void realModeWithOnlyAnthropicEnabledMakesOnlyAnthropicAvailable() {
        ConfigBackedAiProviderAvailabilityService service = new ConfigBackedAiProviderAvailabilityService(
                properties(false, false, true, false)
        );

        assertThat(service.runtimeMode()).isEqualTo(AiRuntimeMode.REAL);
        assertThat(service.availableProviders()).containsExactly(AiProvider.ANTHROPIC);
    }

    @Test
    void realModeWithOnlyGeminiEnabledMakesOnlyGeminiAvailable() {
        ConfigBackedAiProviderAvailabilityService service = new ConfigBackedAiProviderAvailabilityService(
                properties(false, false, false, true)
        );

        assertThat(service.runtimeMode()).isEqualTo(AiRuntimeMode.REAL);
        assertThat(service.availableProviders()).containsExactly(AiProvider.GOOGLE_GEMINI);
    }

    @Test
    void isProviderAvailableReturnsFalseForNullProvider() {
        ConfigBackedAiProviderAvailabilityService service = new ConfigBackedAiProviderAvailabilityService(
                properties(true, false, false, false)
        );

        assertThat(service.isProviderAvailable(null)).isFalse();
    }

    @Test
    void availableProvidersIsUnmodifiable() {
        ConfigBackedAiProviderAvailabilityService service = new ConfigBackedAiProviderAvailabilityService(
                properties(false, true, false, false)
        );

        Set<AiProvider> availableProviders = service.availableProviders();

        assertThatThrownBy(() -> availableProviders.add(AiProvider.ANTHROPIC))
                .isInstanceOf(UnsupportedOperationException.class);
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
}
