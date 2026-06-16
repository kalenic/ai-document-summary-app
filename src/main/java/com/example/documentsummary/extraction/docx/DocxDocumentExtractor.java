package com.example.documentsummary.extraction.docx;

import com.example.documentsummary.extraction.SpecificDocumentExtractor;
import com.example.documentsummary.extraction.exception.CorruptedDocumentException;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.extraction.model.DocumentType;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class DocxDocumentExtractor implements SpecificDocumentExtractor {

    @Override
    public boolean supports(DocumentType documentType) {
        return documentType == DocumentType.DOCX;
    }

    @Override
    public ExtractedDocument extract(Path filePath, DocumentExtractionContext context) {
        try (InputStream inputStream = Files.newInputStream(filePath);
             XWPFDocument document = new XWPFDocument(inputStream)) {
            List<String> parts = new ArrayList<>();

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                String text = paragraph.getText();
                if (text != null && !text.isBlank()) {
                    parts.add(text.trim());
                }
            }

            for (XWPFTable table : document.getTables()) {
                for (XWPFTableRow row : table.getRows()) {
                    for (XWPFTableCell cell : row.getTableCells()) {
                        String text = cell.getText();
                        if (text != null && !text.isBlank()) {
                            parts.add(text.trim());
                        }
                    }
                }
            }

            String rawText = String.join("\n\n", parts);
            return new ExtractedDocument(
                    rawText,
                    false,
                    new DocumentExtractionMetadata(
                            context.detectedContentType(),
                            null,
                            rawText.length()
                    )
            );
        } catch (IOException | RuntimeException e) {
            throw new CorruptedDocumentException("Failed to read DOCX document", e);
        }
    }
}
