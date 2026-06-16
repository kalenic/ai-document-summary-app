package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.jobs")
public record MaintenanceProperties(
        int maxAttempts,
        Duration processingLockTimeout,
        Duration resultTtl,
        Duration failedResultTtl,
        StaleProcessingRecovery staleProcessingRecovery,
        ExpiredResultCleanup expiredResultCleanup
) {
    public record StaleProcessingRecovery(
            boolean enabled,
            Duration interval,
            int batchSize,
            Duration retryDelay
    ) {
    }

    public record ExpiredResultCleanup(
            boolean enabled,
            Duration interval,
            int batchSize
    ) {
    }
}

