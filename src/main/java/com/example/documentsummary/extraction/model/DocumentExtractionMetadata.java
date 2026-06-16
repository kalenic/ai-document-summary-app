package com.example.documentsummary.extraction.model;

import java.util.Objects;

public record DocumentExtractionMetadata(
        String detectedContentType,
        Integer pageCount,
        Integer characterCountBeforeNormalization
) {
    public DocumentExtractionMetadata {
        Objects.requireNonNull(detectedContentType, "detectedContentType must not be null");
    }
}
