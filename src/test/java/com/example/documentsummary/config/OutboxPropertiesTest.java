package com.example.documentsummary.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class)
            .withPropertyValues(
                    "app.outbox.publisher.enabled=true",
                    "app.outbox.publisher.batch-size=10",
                    "app.outbox.publisher.poll-interval=1s",
                    "app.outbox.publisher.publish-lock-timeout=2m",
                    "app.outbox.publisher.max-publish-attempts=5",
                    "app.outbox.stale-publishing-recovery.enabled=true",
                    "app.outbox.stale-publishing-recovery.interval=1m",
                    "app.outbox.stale-publishing-recovery.batch-size=100",
                    "app.outbox.cleanup.enabled=true",
                    "app.outbox.cleanup.interval=10m",
                    "app.outbox.cleanup.published-retention=72h",
                    "app.outbox.cleanup.failed-retention=7d",
                    "app.outbox.cleanup.batch-size=500"
            );

    @Test
    void bindsOutboxProperties() {
        contextRunner.run(context -> {
            OutboxProperties properties = context.getBean(OutboxProperties.class);

            assertThat(properties.publisher().enabled()).isTrue();
            assertThat(properties.publisher().batchSize()).isEqualTo(10);
            assertThat(properties.publisher().pollInterval()).isEqualTo(Duration.ofSeconds(1));
            assertThat(properties.publisher().publishLockTimeout()).isEqualTo(Duration.ofMinutes(2));
            assertThat(properties.publisher().maxPublishAttempts()).isEqualTo(5);

            assertThat(properties.stalePublishingRecovery().enabled()).isTrue();
            assertThat(properties.stalePublishingRecovery().interval()).isEqualTo(Duration.ofMinutes(1));
            assertThat(properties.stalePublishingRecovery().batchSize()).isEqualTo(100);

            assertThat(properties.cleanup().enabled()).isTrue();
            assertThat(properties.cleanup().interval()).isEqualTo(Duration.ofMinutes(10));
            assertThat(properties.cleanup().publishedRetention()).isEqualTo(Duration.ofHours(72));
            assertThat(properties.cleanup().failedRetention()).isEqualTo(Duration.ofDays(7));
            assertThat(properties.cleanup().batchSize()).isEqualTo(500);
        });
    }

    @Configuration
    @EnableConfigurationProperties(OutboxProperties.class)
    static class TestConfig {
    }
}
