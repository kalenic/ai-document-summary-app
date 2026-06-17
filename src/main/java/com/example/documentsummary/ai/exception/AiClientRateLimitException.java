package com.example.documentsummary.ai.exception;

public class AiClientRateLimitException extends AiClientException {
    public AiClientRateLimitException(String message) {
        super(message);
    }
}
