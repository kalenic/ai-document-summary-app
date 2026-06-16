package com.example.documentsummary.application;

import com.example.documentsummary.application.exception.EmptyFileException;
import com.example.documentsummary.application.exception.FileTooLargeException;
import com.example.documentsummary.application.exception.MissingFileException;
import com.example.documentsummary.application.exception.UnsupportedUploadTypeException;
import com.example.documentsummary.config.ProcessingLimitProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadRequestValidatorTest {

    private UploadRequestValidator validator;

    @BeforeEach
    void setUp() {
        ProcessingLimitProperties limits = new ProcessingLimitProperties(
                1024,
                500,
                1_000_000,
                250_000,
                100,
                120,
                Duration.ofMinutes(20)
        );
        validator = new UploadRequestValidator(limits);
    }

    @Test
    void rejectsMissingFile() {
        assertThatThrownBy(() -> validator.validate(null))
                .isInstanceOf(MissingFileException.class);
    }

    @Test
    void rejectsEmptyFile() {
        var file = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);

        assertThatThrownBy(() -> validator.validate(file))
                .isInstanceOf(EmptyFileException.class);
    }

    @Test
    void rejectsFileTooLarge() {
        var file = new MockMultipartFile("file", "big.txt", "text/plain", new byte[2048]);

        assertThatThrownBy(() -> validator.validate(file))
                .isInstanceOf(FileTooLargeException.class);
    }

    @Test
    void acceptsTextFile() {
        var file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello world".getBytes());

        var result = validator.validate(file);

        assertThat(result.fileSizeBytes()).isEqualTo(11);
        assertThat(result.contentType()).startsWith("text/");
        assertThat(result.originalFilename()).isEqualTo("doc.txt");
    }

    @Test
    void rejectsUnsupportedFileType() {
        var file = new MockMultipartFile("file", "data.bin", "application/octet-stream",
                new byte[] {0x00, 0x01, 0x02, 0x03});

        assertThatThrownBy(() -> validator.validate(file))
                .isInstanceOf(UnsupportedUploadTypeException.class);
    }
}
