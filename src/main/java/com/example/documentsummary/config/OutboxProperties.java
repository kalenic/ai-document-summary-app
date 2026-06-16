package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.outbox")
public record OutboxProperties(
        Publisher publisher,
        StalePublishingRecovery stalePublishingRecovery,
        Cleanup cleanup
) {

    public record Publisher(
            boolean enabled,
            int batchSize,
            Duration pollInterval,
            Duration publishLockTimeout,
            int maxPublishAttempts
    ) {
    }

    public record StalePublishingRecovery(
            boolean enabled,
            Duration interval,
            int batchSize
    ) {
    }

    public record Cleanup(
            boolean enabled,
            Duration interval,
            Duration publishedRetention,
            Duration failedRetention,
            int batchSize
    ) {
    }
}

