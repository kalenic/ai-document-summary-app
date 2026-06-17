package com.example.documentsummary.ai.client;

import com.example.documentsummary.processing.token.ApproximateTokenEstimator;
import com.example.documentsummary.processing.token.TokenEstimator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

class FakeAiClientConditionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(FakeAiClientConfiguration.class, TestDependencies.class);

    @Test
    void registersFakeClientWhenEnabledTrue() {
        contextRunner
                .withPropertyValues("app.ai.fake.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(AiClient.class);
                    assertThat(context).hasSingleBean(FakeAiClient.class);
                });
    }

    @Test
    void doesNotRegisterFakeClientWhenEnabledFalse() {
        contextRunner
                .withPropertyValues("app.ai.fake.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(FakeAiClient.class);
                    assertThat(context).doesNotHaveBean(AiClient.class);
                });
    }

    @Test
    void doesNotRegisterFakeClientWhenPropertyMissing() {
        contextRunner.run(context -> {
            assertThat(context).doesNotHaveBean(FakeAiClient.class);
            assertThat(context).doesNotHaveBean(AiClient.class);
        });
    }

    @Configuration
    @Import(FakeAiClient.class)
    static class FakeAiClientConfiguration {
    }

    @Configuration
    static class TestDependencies {
        @Bean
        TokenEstimator tokenEstimator() {
            return new ApproximateTokenEstimator();
        }
    }
}
