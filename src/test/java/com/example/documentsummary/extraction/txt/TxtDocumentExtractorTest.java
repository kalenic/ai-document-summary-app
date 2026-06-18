package com.example.documentsummary.extraction.txt;

import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.model.DocumentExtractionContext;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.text.DefaultExtractedTextNormalizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TxtDocumentExtractorTest {

    private final TxtDocumentExtractor extractor = new TxtDocumentExtractor();
    private final DefaultExtractedTextNormalizer normalizer = new DefaultExtractedTextNormalizer();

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
    void extractsUtf8TextWithBomAndNormalizesCleanly() throws IOException {
        Path file = tempDir.resolve("bom-doc.txt");
        byte[] content = "Hello world".getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[content.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(content, 0, withBom, 3, content.length);
        Files.write(file, withBom);

        ExtractedDocument extracted = extractor.extract(file, context("text/plain"));

        assertThat(extracted.text()).startsWith("\uFEFF");
        assertThat(normalizer.normalize(extracted.text()).value()).isEqualTo("Hello world");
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
