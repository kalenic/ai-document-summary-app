package com.example.documentsummary.ai.exception;

import com.example.documentsummary.ai.model.AiProvider;

public class AiClientException extends RuntimeException {

    private final AiProvider provider;
    private final String model;
    private final Integer httpStatus;
    private final AiProviderFailureReason reason;

    public AiClientException(String message) {
        this(message, null, null, null, null, null);
    }

    public AiClientException(String message, Throwable cause) {
        this(message, cause, null, null, null, null);
    }

    protected AiClientException(
            String message,
            Throwable cause,
            AiProvider provider,
            String model,
            Integer httpStatus,
            AiProviderFailureReason reason
    ) {
        super(message, cause);
        this.provider = provider;
        this.model = model;
        this.httpStatus = httpStatus;
        this.reason = reason;
    }

    public AiProvider provider() {
        return provider;
    }

    public String model() {
        return model;
    }

    public Integer httpStatus() {
        return httpStatus;
    }

    public AiProviderFailureReason reason() {
        return reason;
    }
}
