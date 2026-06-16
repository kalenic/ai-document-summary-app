package com.example.documentsummary.application.exception;

public class UnsupportedUploadTypeException extends RuntimeException {
    public UnsupportedUploadTypeException(String contentType) {
        super("Unsupported upload type: " + contentType);
    }
}

