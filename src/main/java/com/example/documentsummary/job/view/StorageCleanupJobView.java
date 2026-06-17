package com.example.documentsummary.job.view;

import java.util.Objects;
import java.util.UUID;

public record StorageCleanupJobView(
        UUID jobId,
        String storageBucket,
        String storageKey
) {
    public StorageCleanupJobView {
        jobId = Objects.requireNonNull(jobId, "jobId must not be null");
        storageBucket = Objects.requireNonNull(storageBucket, "storageBucket must not be null").trim();
        storageKey = Objects.requireNonNull(storageKey, "storageKey must not be null").trim();

        if (storageBucket.isBlank()) {
            throw new IllegalArgumentException("storageBucket must not be blank");
        }
        if (storageKey.isBlank()) {
            throw new IllegalArgumentException("storageKey must not be blank");
        }
    }
}
