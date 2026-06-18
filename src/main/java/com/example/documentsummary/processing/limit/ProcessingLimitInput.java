package com.example.documentsummary.processing.limit;

import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.text.model.ContentMetrics;

public record ProcessingLimitInput(
        ContentMetrics contentMetrics,
        TokenEstimate tokenEstimate,
        DocumentExtractionMetadata extractionMetadata
) {
    public ProcessingLimitInput {
        if (contentMetrics == null) {
            throw new IllegalArgumentException("contentMetrics must not be null");
        }
        if (tokenEstimate == null) {
            throw new IllegalArgumentException("tokenEstimate must not be null");
        }
        if (extractionMetadata == null) {
            throw new IllegalArgumentException("extractionMetadata must not be null");
        }
    }
}
