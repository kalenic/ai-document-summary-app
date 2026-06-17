package com.example.documentsummary.ai.exception;

public class AiGenerationException extends AiClientException {
    public AiGenerationException(String message) {
        super(message);
    }

    public AiGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
