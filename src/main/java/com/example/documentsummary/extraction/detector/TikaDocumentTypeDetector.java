package com.example.documentsummary.extraction.detector;

import com.example.documentsummary.extraction.model.DocumentType;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

@Component
public class TikaDocumentTypeDetector implements DocumentTypeDetector {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of(
            ".png", ".jpg", ".jpeg", ".gif", ".bmp", ".webp", ".tif", ".tiff"
    );

    private final Tika tika;

    public TikaDocumentTypeDetector() {
        this(new Tika());
    }

    TikaDocumentTypeDetector(Tika tika) {
        this.tika = tika;
    }

    @Override
    public DetectedDocumentType detect(Path filePath, String originalFilename, String declaredContentType) {
        String detectedContentType = detectContentTypeWithTika(filePath, originalFilename);
        DocumentType documentType = mapContentType(detectedContentType);

        if (documentType == DocumentType.UNKNOWN) {
            DocumentType extensionType = mapExtension(originalFilename);
            if (extensionType != DocumentType.UNKNOWN) {
                documentType = extensionType;
                detectedContentType = extensionFallbackContentType(extensionType);
            }
        }

        if (documentType == DocumentType.UNKNOWN
                && declaredContentType != null
                && !declaredContentType.isBlank()) {
            DocumentType declaredType = mapContentType(declaredContentType);
            if (declaredType != DocumentType.UNKNOWN) {
                documentType = declaredType;
                detectedContentType = declaredContentType;
            }
        }

        return new DetectedDocumentType(documentType, detectedContentType);
    }

    private String detectContentTypeWithTika(Path filePath, String originalFilename) {
        try (InputStream inputStream = Files.newInputStream(filePath)) {
            return tika.detect(inputStream, originalFilename);
        } catch (IOException e) {
            return "application/octet-stream";
        }
    }

    private DocumentType mapContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return DocumentType.UNKNOWN;
        }
        String normalized = contentType.toLowerCase(Locale.ROOT);
        if (normalized.equals("application/pdf")) {
            return DocumentType.PDF;
        }
        if (normalized.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            return DocumentType.DOCX;
        }
        if (normalized.equals("text/plain")) {
            return DocumentType.TXT;
        }
        if (normalized.startsWith("image/")) {
            return DocumentType.IMAGE;
        }
        return DocumentType.UNKNOWN;
    }

    private DocumentType mapExtension(String originalFilename) {
        if (originalFilename == null) {
            return DocumentType.UNKNOWN;
        }
        String lower = originalFilename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return DocumentType.PDF;
        }
        if (lower.endsWith(".docx")) {
            return DocumentType.DOCX;
        }
        if (lower.endsWith(".txt")) {
            return DocumentType.TXT;
        }
        for (String extension : IMAGE_EXTENSIONS) {
            if (lower.endsWith(extension)) {
                return DocumentType.IMAGE;
            }
        }
        return DocumentType.UNKNOWN;
    }

    private String extensionFallbackContentType(DocumentType documentType) {
        return switch (documentType) {
            case PDF -> "application/pdf";
            case DOCX -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case TXT -> "text/plain";
            case IMAGE -> "image/*";
            case UNKNOWN -> "application/octet-stream";
        };
    }
}
