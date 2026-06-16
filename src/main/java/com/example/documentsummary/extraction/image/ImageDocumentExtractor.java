package com.example.documentsummary.extraction.image;

import com.example.documentsummary.extraction.SpecificDocumentExtractor;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.extraction.model.DocumentType;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component
public class ImageDocumentExtractor implements SpecificDocumentExtractor {

    @Override
    public boolean supports(DocumentType documentType) {
        return documentType == DocumentType.IMAGE;
    }

    @Override
    public ExtractedDocument extract(Path filePath, DocumentExtractionContext context) {
        return new ExtractedDocument(
                "",
                true,
                new DocumentExtractionMetadata(
                        context.detectedContentType(),
                        null,
                        0
                )
        );
    }
}
