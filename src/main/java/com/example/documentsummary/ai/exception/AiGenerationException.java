package com.example.documentsummary.ai.exception;

import com.example.documentsummary.ai.model.AiProvider;

public class AiGenerationException extends AiClientException {

    public AiGenerationException(String message) {
        super(message);
    }

    public AiGenerationException(String message, Throwable cause) {
        super(message, cause);
    }

    public AiGenerationException(
            String message,
            AiProvider provider,
            String model,
            Integer httpStatus,
            AiProviderFailureReason reason
    ) {
        super(message, null, provider, model, httpStatus, reason);
    }

    public AiGenerationException(
            String message,
            Throwable cause,
            AiProvider provider,
            String model,
            Integer httpStatus,
            AiProviderFailureReason reason
    ) {
        super(message, cause, provider, model, httpStatus, reason);
    }
}
