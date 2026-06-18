package com.example.documentsummary.ai.exception;

import com.example.documentsummary.ai.model.AiProvider;

public class AiClientRateLimitException extends AiClientException {

    public AiClientRateLimitException(String message) {
        super(message);
    }

    public AiClientRateLimitException(
            String message,
            AiProvider provider,
            String model,
            Integer httpStatus,
            AiProviderFailureReason reason
    ) {
        super(message, null, provider, model, httpStatus, reason);
    }
}
