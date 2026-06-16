package com.example.documentsummary.application.exception;

public class MissingFileException extends RuntimeException {
    public MissingFileException() {
        super("Missing file");
    }
}

