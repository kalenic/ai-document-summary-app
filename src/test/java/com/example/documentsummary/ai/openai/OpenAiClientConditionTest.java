package com.example.documentsummary.ai.openai;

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

class OpenAiClientConditionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(OpenAiClientConfiguration.class, TestDependencies.class);

    @Test
    void doesNotRegisterWhenDisabled() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.openai.enabled=false",
                        "app.ai.providers.openai.api-key=",
                        "app.ai.providers.openai.base-url=https://api.openai.com",
                        "app.ai.providers.openai.timeout=60s"
                )
                .run(context -> assertThat(context).doesNotHaveBean(OpenAiClient.class));
    }

    @Test
    void doesNotRegisterWhenPropertyMissing() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(OpenAiClient.class));
    }

    @Test
    void registersWhenEnabledWithApiKey() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.openai.enabled=true",
                        "app.ai.providers.openai.api-key=test-key",
                        "app.ai.providers.openai.base-url=http://localhost:9999",
                        "app.ai.providers.openai.timeout=5s"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(OpenAiClient.class);
                    assertThat(context).hasSingleBean(OpenAiRequestMapper.class);
                });
    }

    @Test
    void failsContextWhenEnabledWithoutApiKey() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.openai.enabled=true",
                        "app.ai.providers.openai.api-key=",
                        "app.ai.providers.openai.base-url=http://localhost:9999",
                        "app.ai.providers.openai.timeout=5s"
                )
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @Import({OpenAiClient.class, OpenAiRequestMapper.class, RestClientFactory.class})
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class OpenAiClientConfiguration {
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
