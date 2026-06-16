package com.example.documentsummary.extraction.exception;

public class PasswordProtectedDocumentException extends DocumentExtractionException {

    public PasswordProtectedDocumentException(String message) {
        super(message);
    }

    public PasswordProtectedDocumentException(String message, Throwable cause) {
        super(message, cause);
    }
}
