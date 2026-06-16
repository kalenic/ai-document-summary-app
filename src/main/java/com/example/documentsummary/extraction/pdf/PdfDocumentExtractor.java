package com.example.documentsummary.extraction.pdf;

import com.example.documentsummary.extraction.SpecificDocumentExtractor;
import com.example.documentsummary.extraction.exception.CorruptedDocumentException;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.exception.PasswordProtectedDocumentException;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.extraction.model.DocumentType;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;

@Component
public class PdfDocumentExtractor implements SpecificDocumentExtractor {

    @Override
    public boolean supports(DocumentType documentType) {
        return documentType == DocumentType.PDF;
    }

    @Override
    public ExtractedDocument extract(Path filePath, DocumentExtractionContext context) {
        try (PDDocument document = Loader.loadPDF(filePath.toFile())) {
            int pageCount = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            String extractedText = stripper.getText(document);
            if (extractedText == null) {
                extractedText = "";
            }

            boolean ocrRequired = pageCount > 0 && extractedText.isBlank();
            return new ExtractedDocument(
                    extractedText,
                    ocrRequired,
                    new DocumentExtractionMetadata(
                            context.detectedContentType(),
                            pageCount,
                            extractedText.length()
                    )
            );
        } catch (InvalidPasswordException e) {
            throw new PasswordProtectedDocumentException("Password-protected PDF is not supported", e);
        } catch (IOException e) {
            throw new CorruptedDocumentException("Failed to read PDF document", e);
        } catch (RuntimeException e) {
            throw new DocumentExtractionException("Failed to extract PDF content", e);
        }
    }
}
