package com.example.documentsummary.extraction.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentExtractionInputTest {

    @Test
    void allowsNullOriginalFilename() {
        DocumentExtractionInput input = new DocumentExtractionInput(null, "text/plain", 10L);

        assertThat(input.originalFilename()).isNull();
        assertThat(input.declaredContentType()).isEqualTo("text/plain");
        assertThat(input.fileSizeBytes()).isEqualTo(10L);
    }

    @Test
    void requiresDeclaredContentType() {
        assertThatThrownBy(() -> new DocumentExtractionInput("doc.txt", null, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("declaredContentType must not be null");
    }
}
