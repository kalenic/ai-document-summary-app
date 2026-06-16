package com.example.documentsummary.storage;

import java.time.Instant;

public record StoredTemporaryFile(
        String bucket,
        String key,
        Instant expiresAt
) {
}

