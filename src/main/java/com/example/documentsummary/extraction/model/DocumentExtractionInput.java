package com.example.documentsummary.extraction.model;

public record DocumentExtractionInput(
        String originalFilename,
        String declaredContentType,
        long fileSizeBytes
) {
    public DocumentExtractionInput {
        if (declaredContentType == null) {
            throw new IllegalArgumentException("declaredContentType must not be null");
        }
    }
}
