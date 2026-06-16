package com.example.documentsummary.extraction.detector;

import com.example.documentsummary.extraction.model.DocumentType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class TikaDocumentTypeDetectorTest {

    private final TikaDocumentTypeDetector detector = new TikaDocumentTypeDetector();

    @TempDir
    Path tempDir;

    @Test
    void detectsPdfByExtension() throws IOException {
        Path file = tempDir.resolve("sample.pdf");
        Files.writeString(file, "%PDF-1.4 minimal");

        DetectedDocumentType detected = detector.detect(file, "sample.pdf", "application/octet-stream");

        assertThat(detected.documentType()).isEqualTo(DocumentType.PDF);
    }

    @Test
    void detectsDocxByExtension() throws IOException {
        Path file = tempDir.resolve("sample.docx");
        Files.write(file, new byte[] {0x50, 0x4B, 0x03, 0x04});

        DetectedDocumentType detected = detector.detect(file, "sample.docx", "application/octet-stream");

        assertThat(detected.documentType()).isEqualTo(DocumentType.DOCX);
    }

    @Test
    void detectsTxtByExtension() throws IOException {
        Path file = tempDir.resolve("sample.txt");
        Files.writeString(file, "hello");

        DetectedDocumentType detected = detector.detect(file, "sample.txt", "application/octet-stream");

        assertThat(detected.documentType()).isEqualTo(DocumentType.TXT);
        assertThat(detected.detectedContentType()).isEqualTo("text/plain");
    }

    @Test
    void detectsImageByExtension() throws IOException {
        Path file = tempDir.resolve("sample.png");
        Files.write(file, new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47});

        DetectedDocumentType detected = detector.detect(file, "sample.png", "application/octet-stream");

        assertThat(detected.documentType()).isEqualTo(DocumentType.IMAGE);
    }

    @Test
    void unknownTypeReturnsUnknown() throws IOException {
        Path file = tempDir.resolve("sample.bin");
        Files.write(file, new byte[] {0x01, 0x02, 0x03});

        DetectedDocumentType detected = detector.detect(file, "sample.bin", "application/octet-stream");

        assertThat(detected.documentType()).isEqualTo(DocumentType.UNKNOWN);
    }

    @Test
    void detectsTxtFromDeclaredContentTypeWhenFilenameIsNull() throws IOException {
        Path file = tempDir.resolve("input");
        Files.write(file, new byte[] {0x01, 0x02, 0x03});

        DetectedDocumentType detected = detector.detect(file, null, "text/plain");

        assertThat(detected.documentType()).isEqualTo(DocumentType.TXT);
        assertThat(detected.detectedContentType()).isEqualTo("text/plain");
    }
}
