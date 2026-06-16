package com.example.documentsummary.extraction.txt;

import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TxtDocumentExtractorTest {

    private final TxtDocumentExtractor extractor = new TxtDocumentExtractor();

    @TempDir
    Path tempDir;

    @Test
    void extractsUtf8Text() throws IOException {
        Path file = tempDir.resolve("doc.txt");
        Files.writeString(file, "hello world");

        ExtractedDocument extracted = extractor.extract(file, context("text/plain"));

        assertThat(extracted.text()).isEqualTo("hello world");
        assertThat(extracted.ocrRequired()).isFalse();
        assertThat(extracted.metadata().characterCountBeforeNormalization()).isEqualTo(11);
        assertThat(extracted.metadata().pageCount()).isNull();
    }

    @Test
    void wrapsIoFailure() {
        Path missing = tempDir.resolve("missing.txt");

        assertThatThrownBy(() -> extractor.extract(missing, context("text/plain")))
                .isInstanceOf(DocumentExtractionException.class)
                .hasMessageContaining("Failed to read text file");
    }

    private DocumentExtractionContext context(String detectedContentType) {
        return new DocumentExtractionContext("doc.txt", "text/plain", detectedContentType, 11L);
    }
}
