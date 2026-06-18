package com.example.documentsummary.ai.exception;

import com.example.documentsummary.ai.model.AiProvider;

public class AiClientUnavailableException extends AiClientException {

    public AiClientUnavailableException(String message) {
        super(message);
    }

    public AiClientUnavailableException(
            String message,
            AiProvider provider,
            String model,
            Integer httpStatus,
            AiProviderFailureReason reason
    ) {
        super(message, null, provider, model, httpStatus, reason);
    }
}
