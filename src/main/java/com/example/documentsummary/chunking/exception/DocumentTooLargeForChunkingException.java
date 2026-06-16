package com.example.documentsummary.chunking.exception;

public class DocumentTooLargeForChunkingException extends RuntimeException {

    public DocumentTooLargeForChunkingException(String message) {
        super(message);
    }
}
