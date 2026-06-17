package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.profile.AiProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AiRuntimeConfigurationContextTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(RuntimeConfigurationTestConfiguration.class);

    @Test
    void contextFailsWhenFakeAndOpenAiAreBothEnabled() {
        contextRunner
                .withPropertyValues(
                        "app.ai.fake.enabled=true",
                        "app.ai.providers.openai.enabled=true",
                        "app.ai.providers.openai.api-key=test-key",
                        "app.ai.providers.openai.base-url=http://localhost:9999",
                        "app.ai.providers.openai.timeout=5s",
                        "app.ai.providers.anthropic.enabled=false",
                        "app.ai.providers.anthropic.api-key=",
                        "app.ai.providers.anthropic.base-url=https://api.anthropic.com",
                        "app.ai.providers.anthropic.timeout=60s",
                        "app.ai.providers.anthropic.anthropic-version=2023-06-01",
                        "app.ai.providers.gemini.enabled=false",
                        "app.ai.providers.gemini.api-key=",
                        "app.ai.providers.gemini.base-url=https://generativelanguage.googleapis.com",
                        "app.ai.providers.gemini.timeout=60s"
                )
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void contextFailsWhenFakeDisabledAndNoRealProviderEnabled() {
        contextRunner
                .withPropertyValues(
                        "app.ai.fake.enabled=false",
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
                        "app.ai.providers.gemini.timeout=60s"
                )
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void contextStartsInDefaultFakeMode() {
        contextRunner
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
                        "app.ai.providers.gemini.timeout=60s"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(AiRuntimeConfigurationValidator.class);
                    assertThat(context).hasSingleBean(ConfigBackedAiProviderAvailabilityService.class);
                    assertThat(context).hasSingleBean(AiClient.class);
                });
    }

    @Configuration
    @Import({
            ConfigBackedAiProviderAvailabilityService.class,
            AiRuntimeConfigurationValidator.class
    })
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class RuntimeConfigurationTestConfiguration {

        @Bean
        AiProfileRepository aiProfileRepository() {
            return new StubProfileRepository(List.of(
                    new AiProfile(
                            "standard-openai-gpt-4o-mini",
                            AiSummaryMode.STANDARD,
                            AiProvider.OPENAI,
                            "gpt-4o-mini",
                            120_000,
                            2_000,
                            12_000,
                            300,
                            1,
                            true
                    )
            ));
        }

        @Bean
        AiClient fakeAiClient() {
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
    }

    private static final class StubProfileRepository implements AiProfileRepository {
        private final List<AiProfile> profiles;

        private StubProfileRepository(List<AiProfile> profiles) {
            this.profiles = List.copyOf(profiles);
        }

        @Override
        public List<AiProfile> findEnabledProfiles() {
            return profiles;
        }

        @Override
        public List<AiProfile> findEnabledProfilesByMode(AiSummaryMode mode) {
            return profiles.stream().filter(profile -> profile.mode() == mode).toList();
        }
    }
}
