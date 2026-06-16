package com.example.documentsummary.application;

import com.example.documentsummary.application.exception.EmptyFileException;
import com.example.documentsummary.application.exception.FileTooLargeException;
import com.example.documentsummary.application.exception.MissingFileException;
import com.example.documentsummary.application.exception.UnsupportedUploadTypeException;
import com.example.documentsummary.config.ProcessingLimitProperties;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Component
public class UploadRequestValidator {

    private final ProcessingLimitProperties processingLimitProperties;
    private final Tika tika;

    public UploadRequestValidator(ProcessingLimitProperties processingLimitProperties) {
        this.processingLimitProperties = processingLimitProperties;
        this.tika = new Tika();
    }

    public UploadValidation validate(MultipartFile file) {
        if (file == null) {
            throw new MissingFileException();
        }
        if (file.isEmpty() || file.getSize() == 0) {
            throw new EmptyFileException();
        }

        long size = file.getSize();
        if (size > processingLimitProperties.maxFileSizeBytes()) {
            throw new FileTooLargeException(processingLimitProperties.maxFileSizeBytes());
        }

        String detectedContentType;
        try {
            detectedContentType = tika.detect(file.getInputStream());
        } catch (IOException e) {
            throw new UnsupportedUploadTypeException("unreadable upload (detection failed)");
        }

        if (isSupportedUploadContentType(detectedContentType)) {
            return new UploadValidation(file.getOriginalFilename(), detectedContentType, size);
        }

        throw new UnsupportedUploadTypeException(detectedContentType);
    }

    private boolean isSupportedUploadContentType(String detectedContentType) {
        if (detectedContentType == null) {
            return false;
        }
        String ct = detectedContentType.toLowerCase();
        return ct.startsWith("application/pdf")
                || ct.contains("wordprocessingml.document")
                || ct.startsWith("text/")
                || ct.startsWith("image/");
    }

    public record UploadValidation(String originalFilename, String contentType, long fileSizeBytes) {
    }
}

