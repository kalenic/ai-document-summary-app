package com.example.documentsummary.extraction;

import com.example.documentsummary.extraction.detector.DetectedDocumentType;
import com.example.documentsummary.extraction.detector.DocumentTypeDetector;
import com.example.documentsummary.extraction.exception.UnsupportedDocumentTypeException;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.DocumentExtractionInput;
import com.example.documentsummary.extraction.model.DocumentType;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.storage.ProcessingInputFile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class DefaultDocumentExtractor implements DocumentExtractor {

    private final DocumentTypeDetector documentTypeDetector;
    private final List<SpecificDocumentExtractor> extractors;

    public DefaultDocumentExtractor(
            DocumentTypeDetector documentTypeDetector,
            List<SpecificDocumentExtractor> extractors
    ) {
        this.documentTypeDetector = documentTypeDetector;
        this.extractors = extractors;
    }

    @Override
    public ExtractedDocument extract(ProcessingInputFile inputFile, DocumentExtractionInput input) {
        Objects.requireNonNull(inputFile, "inputFile must not be null");
        Objects.requireNonNull(input, "input must not be null");

        DetectedDocumentType detected = documentTypeDetector.detect(
                inputFile.path(),
                input.originalFilename(),
                input.declaredContentType()
        );

        if (detected.documentType() == DocumentType.UNKNOWN) {
            throw new UnsupportedDocumentTypeException("Unsupported document type");
        }

        DocumentExtractionContext context = new DocumentExtractionContext(
                input.originalFilename(),
                input.declaredContentType(),
                detected.detectedContentType(),
                input.fileSizeBytes()
        );

        return extractors.stream()
                .filter(extractor -> extractor.supports(detected.documentType()))
                .findFirst()
                .orElseThrow(() -> new UnsupportedDocumentTypeException("No extractor for document type"))
                .extract(inputFile.path(), context);
    }
}
