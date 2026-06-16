package com.example.documentsummary.application.exception;

public class FileTooLargeException extends RuntimeException {
    public FileTooLargeException(long maxBytes) {
        super("File too large. Max allowed bytes: " + maxBytes);
    }
}

