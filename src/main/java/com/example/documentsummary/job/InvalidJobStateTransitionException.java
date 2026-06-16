package com.example.documentsummary.job;

public class InvalidJobStateTransitionException extends RuntimeException {

    public InvalidJobStateTransitionException(String message) {
        super(message);
    }
}

