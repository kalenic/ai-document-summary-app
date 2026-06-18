package com.example.documentsummary.ai.runtime;

import com.example.documentsummary.ai.anthropic.AnthropicClient;
import com.example.documentsummary.ai.anthropic.AnthropicRequestMapper;
import com.example.documentsummary.ai.gemini.GeminiClient;
import com.example.documentsummary.ai.gemini.GeminiRequestMapper;
import com.example.documentsummary.ai.http.RestClientFactory;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.openai.OpenAiClient;
import com.example.documentsummary.ai.openai.OpenAiRequestMapper;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.profile.AiProfileRepository;
import com.example.documentsummary.ai.profile.ConfigBackedAiProfileRepository;
import com.example.documentsummary.ai.provider.AiRuntimeConfigurationValidator;
import com.example.documentsummary.ai.provider.ConfigBackedAiProviderAvailabilityService;
import com.example.documentsummary.config.AiProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RealProviderLocalProfileConfigurationTest {

    private final ApplicationContextRunner openAiContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(OpenAiRuntimeConfiguration.class, SharedDependencies.class);

    private final ApplicationContextRunner anthropicContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(AnthropicRuntimeConfiguration.class, SharedDependencies.class);

    private final ApplicationContextRunner geminiContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(GeminiRuntimeConfiguration.class, SharedDependencies.class);

    @Test
    void realOpenAiProfileStartsWhenOpenAiEnabledFakeDisabledAndApiKeyPresent() {
        openAiContextRunner
                .withPropertyValues(realOpenAiLocalProperties("test-openai-key"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(OpenAiClient.class);
                    assertThat(context).hasSingleBean(AiRuntimeConfigurationValidator.class);
                });
    }

    @Test
    void realAnthropicProfileStartsWhenAnthropicEnabledFakeDisabledAndApiKeyPresent() {
        anthropicContextRunner
                .withPropertyValues(realAnthropicLocalProperties("test-anthropic-key"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(AnthropicClient.class);
                    assertThat(context).hasSingleBean(AiRuntimeConfigurationValidator.class);
                });
    }

    @Test
    void realGeminiProfileStartsWhenGeminiEnabledFakeDisabledAndApiKeyPresent() {
        geminiContextRunner
                .withPropertyValues(realGeminiLocalProperties("test-gemini-key"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(GeminiClient.class);
                    assertThat(context).hasSingleBean(AiRuntimeConfigurationValidator.class);
                });
    }

    @Test
    void realOpenAiProfileFailsWhenApiKeyMissing() {
        openAiContextRunner
                .withPropertyValues(realOpenAiLocalProperties(""))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void realAnthropicProfileFailsWhenApiKeyMissing() {
        anthropicContextRunner
                .withPropertyValues(realAnthropicLocalProperties(""))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void realGeminiProfileFailsWhenApiKeyMissing() {
        geminiContextRunner
                .withPropertyValues(realGeminiLocalProperties(""))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void realGeminiFreeLocalProfileStartsWithFreeTierGeminiProfiles() {
        geminiContextRunner
                .withPropertyValues(realGeminiFreeLocalProperties("test-gemini-key"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(GeminiClient.class);
                    assertThat(context).hasSingleBean(AiRuntimeConfigurationValidator.class);

                    AiProperties properties = context.getBean(AiProperties.class);
                    assertThat(properties.fake().enabled()).isFalse();
                    assertThat(properties.providers().openai().enabled()).isFalse();
                    assertThat(properties.providers().anthropic().enabled()).isFalse();
                    assertThat(properties.providers().gemini().enabled()).isTrue();

                    AiProfileRepository profileRepository = context.getBean(AiProfileRepository.class);
                    List<AiProfile> profiles = profileRepository.findEnabledProfiles();
                    assertThat(profiles).hasSize(2);
                    assertThat(profiles)
                            .allMatch(profile -> profile.provider() == AiProvider.GOOGLE_GEMINI)
                            .allMatch(profile -> "gemini-3.1-flash-lite".equals(profile.model()));
                    assertThat(profiles)
                            .extracting(AiProfile::profileId)
                            .containsExactlyInAnyOrder(
                                    "standard-gemini-flash-lite-free",
                                    "deep-analysis-gemini-flash-lite-free"
                            );
                    assertThat(profiles)
                            .extracting(AiProfile::mode)
                            .containsExactlyInAnyOrder(
                                    AiSummaryMode.STANDARD,
                                    AiSummaryMode.DEEP_ANALYSIS
                            );
                });
    }

    private static String[] realOpenAiLocalProperties(String openAiApiKey) {
        List<String> properties = new ArrayList<>(commonModeSelectionProperties());
        properties.add("app.ai.fake.enabled=false");
        properties.add("app.ai.providers.openai.enabled=true");
        properties.add("app.ai.providers.openai.api-key=" + openAiApiKey);
        properties.add("app.ai.providers.openai.base-url=https://api.openai.com");
        properties.add("app.ai.providers.openai.timeout=60s");
        properties.addAll(disabledAnthropicProviderProperties());
        properties.addAll(disabledGeminiProviderProperties());
        properties.addAll(openAiProfileProperties());
        return properties.toArray(String[]::new);
    }

    private static String[] realAnthropicLocalProperties(String anthropicApiKey) {
        List<String> properties = new ArrayList<>(commonModeSelectionProperties());
        properties.add("app.ai.fake.enabled=false");
        properties.addAll(disabledOpenAiProviderProperties());
        properties.add("app.ai.providers.anthropic.enabled=true");
        properties.add("app.ai.providers.anthropic.api-key=" + anthropicApiKey);
        properties.add("app.ai.providers.anthropic.base-url=https://api.anthropic.com");
        properties.add("app.ai.providers.anthropic.timeout=60s");
        properties.add("app.ai.providers.anthropic.anthropic-version=2023-06-01");
        properties.addAll(disabledGeminiProviderProperties());
        properties.addAll(anthropicProfileProperties());
        return properties.toArray(String[]::new);
    }

    private static String[] realGeminiLocalProperties(String geminiApiKey) {
        List<String> properties = new ArrayList<>(commonModeSelectionProperties());
        properties.add("app.ai.fake.enabled=false");
        properties.addAll(disabledOpenAiProviderProperties());
        properties.addAll(disabledAnthropicProviderProperties());
        properties.add("app.ai.providers.gemini.enabled=true");
        properties.add("app.ai.providers.gemini.api-key=" + geminiApiKey);
        properties.add("app.ai.providers.gemini.base-url=https://generativelanguage.googleapis.com");
        properties.add("app.ai.providers.gemini.timeout=60s");
        properties.addAll(geminiProfileProperties());
        return properties.toArray(String[]::new);
    }

    private static String[] realGeminiFreeLocalProperties(String geminiApiKey) {
        List<String> properties = new ArrayList<>(commonModeSelectionProperties());
        properties.add("app.ai.fake.enabled=false");
        properties.addAll(disabledOpenAiProviderProperties());
        properties.addAll(disabledAnthropicProviderProperties());
        properties.add("app.ai.providers.gemini.enabled=true");
        properties.add("app.ai.providers.gemini.api-key=" + geminiApiKey);
        properties.add("app.ai.providers.gemini.base-url=https://generativelanguage.googleapis.com");
        properties.add("app.ai.providers.gemini.timeout=60s");
        properties.addAll(geminiFreeTierProfileProperties());
        return properties.toArray(String[]::new);
    }

    private static List<String> commonModeSelectionProperties() {
        return List.of(
                "app.ai.mode-selection.standard-auto-max-tokens=50000",
                "app.ai.mode-selection.deep-analysis-auto-max-tokens=150000"
        );
    }

    private static List<String> disabledOpenAiProviderProperties() {
        return List.of(
                "app.ai.providers.openai.enabled=false",
                "app.ai.providers.openai.api-key=",
                "app.ai.providers.openai.base-url=https://api.openai.com",
                "app.ai.providers.openai.timeout=60s"
        );
    }

    private static List<String> disabledAnthropicProviderProperties() {
        return List.of(
                "app.ai.providers.anthropic.enabled=false",
                "app.ai.providers.anthropic.api-key=",
                "app.ai.providers.anthropic.base-url=https://api.anthropic.com",
                "app.ai.providers.anthropic.timeout=60s",
                "app.ai.providers.anthropic.anthropic-version=2023-06-01"
        );
    }

    private static List<String> disabledGeminiProviderProperties() {
        return List.of(
                "app.ai.providers.gemini.enabled=false",
                "app.ai.providers.gemini.api-key=",
                "app.ai.providers.gemini.base-url=https://generativelanguage.googleapis.com",
                "app.ai.providers.gemini.timeout=60s"
        );
    }

    private static List<String> openAiProfileProperties() {
        return List.of(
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
    }

    private static List<String> anthropicProfileProperties() {
        return List.of(
                "app.ai.profiles[0].profile-id=standard-anthropic-claude-sonnet-4-6",
                "app.ai.profiles[0].mode=STANDARD",
                "app.ai.profiles[0].provider=ANTHROPIC",
                "app.ai.profiles[0].model=claude-sonnet-4-6",
                "app.ai.profiles[0].max-input-tokens=120000",
                "app.ai.profiles[0].max-output-tokens=2000",
                "app.ai.profiles[0].max-tokens-per-chunk=12000",
                "app.ai.profiles[0].chunk-overlap-tokens=300",
                "app.ai.profiles[0].priority=1",
                "app.ai.profiles[0].enabled=true"
        );
    }

    private static List<String> geminiProfileProperties() {
        return List.of(
                "app.ai.profiles[0].profile-id=standard-gemini-flash",
                "app.ai.profiles[0].mode=STANDARD",
                "app.ai.profiles[0].provider=GOOGLE_GEMINI",
                "app.ai.profiles[0].model=gemini-3.5-flash",
                "app.ai.profiles[0].max-input-tokens=120000",
                "app.ai.profiles[0].max-output-tokens=2000",
                "app.ai.profiles[0].max-tokens-per-chunk=12000",
                "app.ai.profiles[0].chunk-overlap-tokens=300",
                "app.ai.profiles[0].priority=1",
                "app.ai.profiles[0].enabled=true"
        );
    }

    private static List<String> geminiFreeTierProfileProperties() {
        return List.of(
                "app.ai.profiles[0].profile-id=standard-gemini-flash-lite-free",
                "app.ai.profiles[0].mode=STANDARD",
                "app.ai.profiles[0].provider=GOOGLE_GEMINI",
                "app.ai.profiles[0].model=gemini-3.1-flash-lite",
                "app.ai.profiles[0].max-input-tokens=32000",
                "app.ai.profiles[0].max-output-tokens=1000",
                "app.ai.profiles[0].max-tokens-per-chunk=6000",
                "app.ai.profiles[0].chunk-overlap-tokens=200",
                "app.ai.profiles[0].priority=1",
                "app.ai.profiles[0].enabled=true",
                "app.ai.profiles[1].profile-id=deep-analysis-gemini-flash-lite-free",
                "app.ai.profiles[1].mode=DEEP_ANALYSIS",
                "app.ai.profiles[1].provider=GOOGLE_GEMINI",
                "app.ai.profiles[1].model=gemini-3.1-flash-lite",
                "app.ai.profiles[1].max-input-tokens=32000",
                "app.ai.profiles[1].max-output-tokens=1500",
                "app.ai.profiles[1].max-tokens-per-chunk=6000",
                "app.ai.profiles[1].chunk-overlap-tokens=300",
                "app.ai.profiles[1].priority=1",
                "app.ai.profiles[1].enabled=true"
        );
    }

    @Configuration
    @Import({
            OpenAiClient.class,
            OpenAiRequestMapper.class,
            RestClientFactory.class,
            ConfigBackedAiProviderAvailabilityService.class,
            ConfigBackedAiProfileRepository.class,
            AiRuntimeConfigurationValidator.class
    })
    @EnableConfigurationProperties(AiProperties.class)
    static class OpenAiRuntimeConfiguration {
    }

    @Configuration
    @Import({
            AnthropicClient.class,
            AnthropicRequestMapper.class,
            RestClientFactory.class,
            ConfigBackedAiProviderAvailabilityService.class,
            ConfigBackedAiProfileRepository.class,
            AiRuntimeConfigurationValidator.class
    })
    @EnableConfigurationProperties(AiProperties.class)
    static class AnthropicRuntimeConfiguration {
    }

    @Configuration
    @Import({
            GeminiClient.class,
            GeminiRequestMapper.class,
            RestClientFactory.class,
            ConfigBackedAiProviderAvailabilityService.class,
            ConfigBackedAiProfileRepository.class,
            AiRuntimeConfigurationValidator.class
    })
    @EnableConfigurationProperties(AiProperties.class)
    static class GeminiRuntimeConfiguration {
    }

    @Configuration
    static class SharedDependencies {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }
    }
}
