package com.example.documentsummary.processing.deadline;

public class ProcessingTimeoutException extends RuntimeException {

    public ProcessingTimeoutException(String message) {
        super(message);
    }
}
