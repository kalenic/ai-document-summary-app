package com.example.documentsummary.job.view;

import java.util.UUID;

public record StorageCleanupJobView(
        UUID jobId,
        String storageBucket,
        String storageKey
) {
    public StorageCleanupJobView {
        if (jobId == null) {
            throw new IllegalArgumentException("jobId must not be null");
        }
        if (storageBucket == null) {
            throw new IllegalArgumentException("storageBucket must not be null");
        }
        if (storageKey == null) {
            throw new IllegalArgumentException("storageKey must not be null");
        }

        storageBucket = storageBucket.trim();
        storageKey = storageKey.trim();

        if (storageBucket.isBlank()) {
            throw new IllegalArgumentException("storageBucket must not be blank");
        }
        if (storageKey.isBlank()) {
            throw new IllegalArgumentException("storageKey must not be blank");
        }
    }
}
