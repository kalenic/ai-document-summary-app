package com.example.documentsummary.extraction.model;

public record DocumentExtractionMetadata(
        String detectedContentType,
        Integer pageCount,
        Integer characterCountBeforeNormalization
) {
    public DocumentExtractionMetadata {
        if (detectedContentType == null) {
            throw new IllegalArgumentException("detectedContentType must not be null");
        }
    }
}
