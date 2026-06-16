package com.example.documentsummary.extraction.model;

import java.util.Objects;

public record ExtractedDocument(
        String text,
        boolean ocrRequired,
        DocumentExtractionMetadata metadata
) {
    public ExtractedDocument {
        text = text != null ? text : "";
        Objects.requireNonNull(metadata, "metadata must not be null");
    }
}
