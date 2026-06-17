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
        ExpiredResultCleanup expiredResultCleanup,
        StorageCleanup storageCleanup
) {
    public MaintenanceProperties {
        if (staleProcessingRecovery != null) {
            staleProcessingRecovery.validate();
        }
        if (expiredResultCleanup != null) {
            expiredResultCleanup.validate();
        }
        if (storageCleanup != null) {
            storageCleanup.validate();
        }
    }

    public record StaleProcessingRecovery(
            boolean enabled,
            Duration interval,
            int batchSize,
            Duration retryDelay
    ) {
        void validate() {
            if (interval == null || interval.isZero() || interval.isNegative()) {
                throw new IllegalArgumentException("stale-processing-recovery interval must be positive");
            }
            if (batchSize <= 0) {
                throw new IllegalArgumentException("stale-processing-recovery batchSize must be positive");
            }
            if (retryDelay == null || retryDelay.isZero() || retryDelay.isNegative()) {
                throw new IllegalArgumentException("stale-processing-recovery retryDelay must be positive");
            }
        }
    }

    public record ExpiredResultCleanup(
            boolean enabled,
            Duration interval,
            int batchSize
    ) {
        void validate() {
            if (interval == null || interval.isZero() || interval.isNegative()) {
                throw new IllegalArgumentException("expired-result-cleanup interval must be positive");
            }
            if (batchSize <= 0) {
                throw new IllegalArgumentException("expired-result-cleanup batchSize must be positive");
            }
        }
    }

    public record StorageCleanup(
            boolean enabled,
            Duration interval,
            int batchSize
    ) {
        void validate() {
            if (interval == null || interval.isZero() || interval.isNegative()) {
                throw new IllegalArgumentException("storage-cleanup interval must be positive");
            }
            if (batchSize <= 0) {
                throw new IllegalArgumentException("storage-cleanup batchSize must be positive");
            }
        }
    }
}

