package com.example.documentsummary.extraction.detector;

import com.example.documentsummary.extraction.model.DocumentType;

import java.nio.file.Path;

public interface DocumentTypeDetector {
    DetectedDocumentType detect(Path filePath, String originalFilename, String declaredContentType);
}
