package com.example.documentsummary.ai.runtime;

import com.example.documentsummary.ai.anthropic.AnthropicClient;
import com.example.documentsummary.ai.anthropic.AnthropicRequestMapper;
import com.example.documentsummary.ai.client.FakeAiClient;
import com.example.documentsummary.ai.gemini.GeminiClient;
import com.example.documentsummary.ai.gemini.GeminiRequestMapper;
import com.example.documentsummary.ai.http.RestClientFactory;
import com.example.documentsummary.ai.openai.OpenAiClient;
import com.example.documentsummary.ai.openai.OpenAiRequestMapper;
import com.example.documentsummary.processing.token.ApproximateTokenEstimator;
import com.example.documentsummary.processing.token.TokenEstimator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

class RealProviderLocalProfileBeanTest {

    private final ApplicationContextRunner openAiContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(OpenAiBeanConfiguration.class, SharedDependencies.class);

    private final ApplicationContextRunner anthropicContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(AnthropicBeanConfiguration.class, SharedDependencies.class);

    private final ApplicationContextRunner geminiContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(GeminiBeanConfiguration.class, SharedDependencies.class);

    private final ApplicationContextRunner fakeContextRunner = new ApplicationContextRunner()
            .withUserConfiguration(FakeBeanConfiguration.class, SharedDependencies.class);

    @Test
    void openAiClientBeanExistsWhenOpenAiEnabledAndFakeDisabled() {
        openAiContextRunner
                .withPropertyValues(
                        "app.ai.fake.enabled=false",
                        "app.ai.providers.openai.enabled=true",
                        "app.ai.providers.openai.api-key=test-openai-key",
                        "app.ai.providers.openai.base-url=http://localhost:9999",
                        "app.ai.providers.openai.timeout=5s"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(OpenAiClient.class);
                    assertThat(context).doesNotHaveBean(FakeAiClient.class);
                });
    }

    @Test
    void anthropicClientBeanExistsWhenAnthropicEnabledAndFakeDisabled() {
        anthropicContextRunner
                .withPropertyValues(
                        "app.ai.fake.enabled=false",
                        "app.ai.providers.anthropic.enabled=true",
                        "app.ai.providers.anthropic.api-key=test-anthropic-key",
                        "app.ai.providers.anthropic.base-url=http://localhost:9999",
                        "app.ai.providers.anthropic.timeout=5s",
                        "app.ai.providers.anthropic.anthropic-version=2023-06-01"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(AnthropicClient.class);
                    assertThat(context).doesNotHaveBean(FakeAiClient.class);
                });
    }

    @Test
    void geminiClientBeanExistsWhenGeminiEnabledAndFakeDisabled() {
        geminiContextRunner
                .withPropertyValues(
                        "app.ai.fake.enabled=false",
                        "app.ai.providers.gemini.enabled=true",
                        "app.ai.providers.gemini.api-key=test-gemini-key",
                        "app.ai.providers.gemini.base-url=http://localhost:9999",
                        "app.ai.providers.gemini.timeout=5s"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(GeminiClient.class);
                    assertThat(context).doesNotHaveBean(FakeAiClient.class);
                });
    }

    @Test
    void fakeAiClientBeanExistsWhenFakeEnabled() {
        fakeContextRunner
                .withPropertyValues("app.ai.fake.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(FakeAiClient.class));
    }

    @Test
    void fakeAiClientBeanDoesNotExistWhenFakeDisabled() {
        fakeContextRunner
                .withPropertyValues("app.ai.fake.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(FakeAiClient.class));
    }

    @Configuration
    @Import({OpenAiClient.class, OpenAiRequestMapper.class, RestClientFactory.class})
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class OpenAiBeanConfiguration {
    }

    @Configuration
    @Import({AnthropicClient.class, AnthropicRequestMapper.class, RestClientFactory.class})
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class AnthropicBeanConfiguration {
    }

    @Configuration
    @Import({GeminiClient.class, GeminiRequestMapper.class, RestClientFactory.class})
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class GeminiBeanConfiguration {
    }

    @Configuration
    @Import(FakeAiClient.class)
    static class FakeBeanConfiguration {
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

        @Bean
        TokenEstimator tokenEstimator() {
            return new ApproximateTokenEstimator();
        }
    }
}
