package com.example.documentsummary.processing.limit;

import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;

import java.util.Objects;

public record ProcessingLimitInput(
        ContentMetrics contentMetrics,
        TokenEstimate tokenEstimate,
        DocumentExtractionMetadata extractionMetadata
) {
    public ProcessingLimitInput {
        contentMetrics = Objects.requireNonNull(contentMetrics, "contentMetrics must not be null");
        tokenEstimate = Objects.requireNonNull(tokenEstimate, "tokenEstimate must not be null");
        extractionMetadata = Objects.requireNonNull(extractionMetadata, "extractionMetadata must not be null");
    }
}
