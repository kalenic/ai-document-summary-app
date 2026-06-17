package com.example.documentsummary.ai.anthropic;

import com.example.documentsummary.ai.http.RestClientFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

class AnthropicClientConditionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(AnthropicClientConfiguration.class, TestDependencies.class);

    @Test
    void doesNotRegisterWhenDisabled() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.anthropic.enabled=false",
                        "app.ai.providers.anthropic.api-key=",
                        "app.ai.providers.anthropic.base-url=https://api.anthropic.com",
                        "app.ai.providers.anthropic.timeout=60s",
                        "app.ai.providers.anthropic.anthropic-version=2023-06-01"
                )
                .run(context -> assertThat(context).doesNotHaveBean(AnthropicClient.class));
    }

    @Test
    void doesNotRegisterWhenPropertyMissing() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(AnthropicClient.class));
    }

    @Test
    void registersWhenEnabledWithApiKey() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.anthropic.enabled=true",
                        "app.ai.providers.anthropic.api-key=test-key",
                        "app.ai.providers.anthropic.base-url=http://localhost:9999",
                        "app.ai.providers.anthropic.timeout=5s",
                        "app.ai.providers.anthropic.anthropic-version=2023-06-01"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(AnthropicClient.class);
                    assertThat(context).hasSingleBean(AnthropicRequestMapper.class);
                });
    }

    @Test
    void failsContextWhenEnabledWithoutApiKey() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.anthropic.enabled=true",
                        "app.ai.providers.anthropic.api-key=",
                        "app.ai.providers.anthropic.base-url=http://localhost:9999",
                        "app.ai.providers.anthropic.timeout=5s",
                        "app.ai.providers.anthropic.anthropic-version=2023-06-01"
                )
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void failsContextWhenEnabledWithoutAnthropicVersion() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.anthropic.enabled=true",
                        "app.ai.providers.anthropic.api-key=test-key",
                        "app.ai.providers.anthropic.base-url=http://localhost:9999",
                        "app.ai.providers.anthropic.timeout=5s",
                        "app.ai.providers.anthropic.anthropic-version="
                )
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @Import({AnthropicClient.class, AnthropicRequestMapper.class, RestClientFactory.class})
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class AnthropicClientConfiguration {
    }

    @Configuration
    static class TestDependencies {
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
