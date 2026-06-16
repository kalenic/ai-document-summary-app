package com.example.documentsummary.extraction.txt;

import com.example.documentsummary.extraction.SpecificDocumentExtractor;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.extraction.model.DocumentType;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class TxtDocumentExtractor implements SpecificDocumentExtractor {

    @Override
    public boolean supports(DocumentType documentType) {
        return documentType == DocumentType.TXT;
    }

    @Override
    public ExtractedDocument extract(Path filePath, DocumentExtractionContext context) {
        try {
            String rawText = Files.readString(filePath, StandardCharsets.UTF_8);
            return new ExtractedDocument(
                    rawText,
                    false,
                    new DocumentExtractionMetadata(
                            context.detectedContentType(),
                            null,
                            rawText.length()
                    )
            );
        } catch (IOException e) {
            throw new DocumentExtractionException("Failed to read text file", e);
        }
    }
}
