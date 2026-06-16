package com.example.documentsummary.extraction.model;

import java.util.Objects;

public record DocumentExtractionContext(
        String originalFilename,
        String declaredContentType,
        String detectedContentType,
        long fileSizeBytes
) {
    public DocumentExtractionContext {
        Objects.requireNonNull(originalFilename, "originalFilename must not be null");
        Objects.requireNonNull(declaredContentType, "declaredContentType must not be null");
        Objects.requireNonNull(detectedContentType, "detectedContentType must not be null");
    }
}
