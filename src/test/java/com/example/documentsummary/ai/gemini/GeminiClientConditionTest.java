package com.example.documentsummary.ai.gemini;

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

class GeminiClientConditionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(GeminiClientConfiguration.class, TestDependencies.class);

    @Test
    void doesNotRegisterWhenDisabled() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.gemini.enabled=false",
                        "app.ai.providers.gemini.api-key=",
                        "app.ai.providers.gemini.base-url=https://generativelanguage.googleapis.com",
                        "app.ai.providers.gemini.timeout=60s"
                )
                .run(context -> assertThat(context).doesNotHaveBean(GeminiClient.class));
    }

    @Test
    void doesNotRegisterWhenPropertyMissing() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(GeminiClient.class));
    }

    @Test
    void registersWhenEnabledWithApiKey() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.gemini.enabled=true",
                        "app.ai.providers.gemini.api-key=test-key",
                        "app.ai.providers.gemini.base-url=http://localhost:9999",
                        "app.ai.providers.gemini.timeout=5s"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(GeminiClient.class);
                    assertThat(context).hasSingleBean(GeminiRequestMapper.class);
                });
    }

    @Test
    void failsContextWhenEnabledWithoutApiKey() {
        contextRunner
                .withPropertyValues(
                        "app.ai.providers.gemini.enabled=true",
                        "app.ai.providers.gemini.api-key=",
                        "app.ai.providers.gemini.base-url=http://localhost:9999",
                        "app.ai.providers.gemini.timeout=5s"
                )
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @Import({GeminiClient.class, GeminiRequestMapper.class, RestClientFactory.class})
    @EnableConfigurationProperties(com.example.documentsummary.config.AiProperties.class)
    static class GeminiClientConfiguration {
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
