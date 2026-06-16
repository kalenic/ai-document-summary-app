package com.example.documentsummary.extraction.model;

import java.util.Objects;

public record DocumentExtractionInput(
        String originalFilename,
        String declaredContentType,
        long fileSizeBytes
) {
    public DocumentExtractionInput {
        Objects.requireNonNull(originalFilename, "originalFilename must not be null");
        Objects.requireNonNull(declaredContentType, "declaredContentType must not be null");
    }
}
