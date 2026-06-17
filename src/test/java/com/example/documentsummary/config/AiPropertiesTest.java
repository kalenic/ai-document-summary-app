package com.example.documentsummary.config;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AiPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class)
            .withPropertyValues(
                    "app.ai.fake.enabled=true",
                    "app.ai.providers.openai.enabled=false",
                    "app.ai.providers.openai.api-key=",
                    "app.ai.providers.openai.base-url=https://api.openai.com",
                    "app.ai.providers.openai.timeout=60s",
                    "app.ai.providers.anthropic.enabled=false",
                    "app.ai.providers.anthropic.api-key=",
                    "app.ai.providers.anthropic.base-url=https://api.anthropic.com",
                    "app.ai.providers.anthropic.timeout=60s",
                    "app.ai.providers.anthropic.anthropic-version=2023-06-01",
                    "app.ai.providers.gemini.enabled=false",
                    "app.ai.providers.gemini.api-key=",
                    "app.ai.providers.gemini.base-url=https://generativelanguage.googleapis.com",
                    "app.ai.providers.gemini.timeout=60s",
                    "app.ai.mode-selection.standard-auto-max-tokens=50000",
                    "app.ai.mode-selection.deep-analysis-auto-max-tokens=150000",
                    "app.ai.profiles[0].profile-id=standard-openai-gpt-4o-mini",
                    "app.ai.profiles[0].mode=STANDARD",
                    "app.ai.profiles[0].provider=OPENAI",
                    "app.ai.profiles[0].model=gpt-4o-mini",
                    "app.ai.profiles[0].max-input-tokens=120000",
                    "app.ai.profiles[0].max-output-tokens=2000",
                    "app.ai.profiles[0].max-tokens-per-chunk=12000",
                    "app.ai.profiles[0].chunk-overlap-tokens=300",
                    "app.ai.profiles[0].priority=1",
                    "app.ai.profiles[0].enabled=true"
            );

    @Test
    void bindsAiProperties() {
        contextRunner.run(context -> {
            AiProperties properties = context.getBean(AiProperties.class);

            assertThat(properties.modeSelection().standardAutoMaxTokens()).isEqualTo(50000);
            assertThat(properties.modeSelection().deepAnalysisAutoMaxTokens()).isEqualTo(150000);
            assertThat(properties.fake().enabled()).isTrue();
            assertThat(properties.providers().openai().enabled()).isFalse();
            assertThat(properties.providers().openai().baseUrl()).hasToString("https://api.openai.com");
            assertThat(properties.providers().openai().timeout()).isEqualTo(Duration.ofSeconds(60));
            assertThat(properties.providers().anthropic().enabled()).isFalse();
            assertThat(properties.providers().anthropic().baseUrl()).hasToString("https://api.anthropic.com");
            assertThat(properties.providers().anthropic().timeout()).isEqualTo(Duration.ofSeconds(60));
            assertThat(properties.providers().anthropic().anthropicVersion()).isEqualTo("2023-06-01");
            assertThat(properties.providers().gemini().enabled()).isFalse();
            assertThat(properties.providers().gemini().baseUrl())
                    .hasToString("https://generativelanguage.googleapis.com");
            assertThat(properties.providers().gemini().timeout()).isEqualTo(Duration.ofSeconds(60));

            assertThat(properties.profiles()).hasSize(1);
            AiProperties.Profile profile = properties.profiles().getFirst();

            assertThat(profile.profileId()).isEqualTo("standard-openai-gpt-4o-mini");
            assertThat(profile.mode()).isEqualTo(AiSummaryMode.STANDARD);
            assertThat(profile.provider()).isEqualTo(AiProvider.OPENAI);
            assertThat(profile.model()).isEqualTo("gpt-4o-mini");
            assertThat(profile.maxInputTokens()).isEqualTo(120000);
            assertThat(profile.maxOutputTokens()).isEqualTo(2000);
            assertThat(profile.maxTokensPerChunk()).isEqualTo(12000);
            assertThat(profile.chunkOverlapTokens()).isEqualTo(300);
            assertThat(profile.priority()).isEqualTo(1);
            assertThat(profile.enabled()).isTrue();
        });
    }

    @Configuration
    @EnableConfigurationProperties(AiProperties.class)
    static class TestConfig {
    }
}
