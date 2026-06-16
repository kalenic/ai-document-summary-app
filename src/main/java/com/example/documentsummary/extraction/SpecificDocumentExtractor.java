package com.example.documentsummary.extraction;

import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.DocumentType;
import com.example.documentsummary.extraction.model.ExtractedDocument;

import java.nio.file.Path;

public interface SpecificDocumentExtractor {
    boolean supports(DocumentType documentType);

    ExtractedDocument extract(Path filePath, DocumentExtractionContext context);
}
