package com.example.documentsummary.extraction.model;

public record ExtractedDocument(
        String text,
        boolean ocrRequired,
        DocumentExtractionMetadata metadata
) {
    public ExtractedDocument {
        text = text != null ? text : "";
        if (metadata == null) {
            throw new IllegalArgumentException("metadata must not be null");
        }
    }
}
