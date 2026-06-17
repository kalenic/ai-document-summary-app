package com.example.documentsummary.ai.exception;

public class DocumentTooLargeForAiProfileException extends AiPlanningException {
    public DocumentTooLargeForAiProfileException(String message) {
        super(message);
    }
}
