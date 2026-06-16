package com.example.documentsummary.extraction.detector;

import com.example.documentsummary.extraction.model.DocumentType;

public record DetectedDocumentType(
        DocumentType documentType,
        String detectedContentType
) {
}
