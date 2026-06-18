package com.example.documentsummary.extraction.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentExtractionContextTest {

    @Test
    void allowsNullOriginalFilename() {
        DocumentExtractionContext context = new DocumentExtractionContext(
                null,
                "application/octet-stream",
                "text/plain",
                10L
        );

        assertThat(context.originalFilename()).isNull();
        assertThat(context.declaredContentType()).isEqualTo("application/octet-stream");
        assertThat(context.detectedContentType()).isEqualTo("text/plain");
    }

    @Test
    void requiresDeclaredContentType() {
        assertThatThrownBy(() -> new DocumentExtractionContext("doc.txt", null, "text/plain", 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("declaredContentType must not be null");
    }

    @Test
    void requiresDetectedContentType() {
        assertThatThrownBy(() -> new DocumentExtractionContext("doc.txt", "text/plain", null, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("detectedContentType must not be null");
    }
}
