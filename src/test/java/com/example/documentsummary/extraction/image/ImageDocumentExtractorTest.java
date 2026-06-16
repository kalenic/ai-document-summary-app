package com.example.documentsummary.extraction.image;

import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ImageDocumentExtractorTest {

    private final ImageDocumentExtractor extractor = new ImageDocumentExtractor();

    @TempDir
    Path tempDir;

    @Test
    void returnsOcrRequiredWithEmptyText() {
        Path file = tempDir.resolve("image.png");

        ExtractedDocument extracted = extractor.extract(
                file,
                new DocumentExtractionContext("image.png", "image/png", "image/png", 100L)
        );

        assertThat(extracted.text()).isEmpty();
        assertThat(extracted.ocrRequired()).isTrue();
        assertThat(extracted.metadata().characterCountBeforeNormalization()).isZero();
        assertThat(extracted.metadata().detectedContentType()).isEqualTo("image/png");
    }
}
