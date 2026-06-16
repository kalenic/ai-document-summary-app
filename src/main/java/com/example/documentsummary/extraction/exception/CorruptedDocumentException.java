package com.example.documentsummary.extraction.exception;

public class CorruptedDocumentException extends DocumentExtractionException {

    public CorruptedDocumentException(String message) {
        super(message);
    }

    public CorruptedDocumentException(String message, Throwable cause) {
        super(message, cause);
    }
}
