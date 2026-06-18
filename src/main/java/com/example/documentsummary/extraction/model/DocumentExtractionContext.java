package com.example.documentsummary.extraction.model;

public record DocumentExtractionContext(
        String originalFilename,
        String declaredContentType,
        String detectedContentType,
        long fileSizeBytes
) {
    public DocumentExtractionContext {
        if (declaredContentType == null) {
            throw new IllegalArgumentException("declaredContentType must not be null");
        }
        if (detectedContentType == null) {
            throw new IllegalArgumentException("detectedContentType must not be null");
        }
    }
}
