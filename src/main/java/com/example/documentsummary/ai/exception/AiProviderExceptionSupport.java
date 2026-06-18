package com.example.documentsummary.ai.exception;

import com.example.documentsummary.ai.model.AiProvider;
import org.slf4j.Logger;

public final class AiProviderExceptionSupport {

    private AiProviderExceptionSupport() {
    }

    public static AiClientUnavailableException clientNotConfigured(AiProvider provider) {
        return new AiClientUnavailableException(
                "No AI client available for provider " + provider,
                provider,
                null,
                null,
                AiProviderFailureReason.CLIENT_NOT_CONFIGURED
        );
    }

    public static AiClientUnavailableException providerUnavailable(
            Logger log,
            AiProvider provider,
            String model,
            int httpStatus,
            String safeMessage
    ) {
        AiProviderFailureReason reason = httpStatus == 401 || httpStatus == 403
                ? AiProviderFailureReason.AUTHENTICATION_OR_PERMISSION_FAILED
                : AiProviderFailureReason.PROVIDER_UNAVAILABLE;
        logHttpFailure(log, provider, model, httpStatus, reason, AiClientUnavailableException.class);
        return new AiClientUnavailableException(
                safeMessage,
                provider,
                model,
                httpStatus,
                reason
        );
    }

    public static AiClientRateLimitException providerRateLimited(
            Logger log,
            AiProvider provider,
            String model,
            int httpStatus,
            String safeMessage
    ) {
        logHttpFailure(
                log,
                provider,
                model,
                httpStatus,
                AiProviderFailureReason.PROVIDER_RATE_LIMITED,
                AiClientRateLimitException.class
        );
        return new AiClientRateLimitException(
                safeMessage,
                provider,
                model,
                httpStatus,
                AiProviderFailureReason.PROVIDER_RATE_LIMITED
        );
    }

    public static AiGenerationException providerBadRequest(
            Logger log,
            AiProvider provider,
            String model,
            int httpStatus,
            String safeMessage
    ) {
        logHttpFailure(
                log,
                provider,
                model,
                httpStatus,
                AiProviderFailureReason.PROVIDER_BAD_REQUEST,
                AiGenerationException.class
        );
        return new AiGenerationException(
                safeMessage,
                provider,
                model,
                httpStatus,
                AiProviderFailureReason.PROVIDER_BAD_REQUEST
        );
    }

    public static AiGenerationException unexpectedResponse(
            AiProvider provider,
            String model,
            String message
    ) {
        return new AiGenerationException(
                message,
                provider,
                model,
                null,
                AiProviderFailureReason.PROVIDER_UNEXPECTED_RESPONSE
        );
    }

    public static void logHttpFailure(
            Logger log,
            AiProvider provider,
            String model,
            int httpStatus,
            AiProviderFailureReason reason,
            Class<? extends AiClientException> exceptionType
    ) {
        log.warn(
                "AI provider request failed: provider={}, model={}, status={}, reason={}, exceptionType={}",
                provider,
                model,
                httpStatus,
                reason,
                exceptionType.getSimpleName()
        );
    }
}
