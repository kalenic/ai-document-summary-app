package com.example.documentsummary.storage.exception;

public class TemporaryStorageUnavailableException extends RuntimeException {
    public TemporaryStorageUnavailableException(String message) {
        super(message);
    }

    public TemporaryStorageUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}

