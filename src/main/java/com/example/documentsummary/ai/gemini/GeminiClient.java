package com.example.documentsummary.ai.gemini;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.exception.AiClientException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.exception.AiProviderExceptionSupport;
import com.example.documentsummary.ai.exception.AiProviderFailureReason;
import com.example.documentsummary.ai.gemini.model.GeminiCandidate;
import com.example.documentsummary.ai.gemini.model.GeminiContent;
import com.example.documentsummary.ai.gemini.model.GeminiErrorResponse;
import com.example.documentsummary.ai.gemini.model.GeminiGenerateContentRequest;
import com.example.documentsummary.ai.gemini.model.GeminiGenerateContentResponse;
import com.example.documentsummary.ai.gemini.model.GeminiPart;
import com.example.documentsummary.ai.gemini.model.GeminiUsageMetadata;
import com.example.documentsummary.ai.http.RestClientFactory;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.config.AiProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.providers.gemini",
        name = "enabled",
        havingValue = "true"
)
public class GeminiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient restClient;
    private final AiProperties.Gemini properties;
    private final GeminiRequestMapper requestMapper;
    private final ObjectMapper objectMapper;

    public GeminiClient(
            RestClient.Builder restClientBuilder,
            RestClientFactory restClientFactory,
            AiProperties aiProperties,
            GeminiRequestMapper requestMapper,
            ObjectMapper objectMapper
    ) {
        this.properties = aiProperties.providers().gemini();
        this.requestMapper = requestMapper;
        this.objectMapper = objectMapper;

        validateProperties(this.properties);

        this.restClient = restClientFactory.create(
                restClientBuilder,
                this.properties.baseUrl(),
                this.properties.timeout(),
                Map.of(
                        "x-goog-api-key", this.properties.apiKey(),
                        HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE
                )
        );
    }

    @Override
    public boolean supports(AiProvider provider) {
        return provider == AiProvider.GOOGLE_GEMINI;
    }

    @Override
    public AiSummarizationResponse summarize(AiSummarizationRequest request) {
        GeminiGenerateContentRequest geminiRequest = requestMapper.toGeminiRequest(request);
        String modelName = normalizedModelName(request.processingPlan().profile().model());

        try {
            GeminiGenerateContentResponse response = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", modelName)
                    .body(geminiRequest)
                    .retrieve()
                    .body(GeminiGenerateContentResponse.class);

            return mapResponse(response, modelName);
        } catch (RestClientResponseException ex) {
            throw mapHttpException(ex, modelName);
        } catch (AiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiGenerationException(
                    "Gemini summarization failed",
                    ex,
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    null,
                    AiProviderFailureReason.UNKNOWN
            );
        }
    }

    private AiSummarizationResponse mapResponse(GeminiGenerateContentResponse response, String modelName) {
        if (response == null) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    "Gemini returned empty response"
            );
        }

        if (response.promptFeedback() != null
                && response.promptFeedback().blockReason() != null
                && !response.promptFeedback().blockReason().isBlank()) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    "Gemini blocked prompt: " + response.promptFeedback().blockReason()
            );
        }

        String outputText = extractText(response);
        if (outputText == null || outputText.isBlank()) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    "Gemini returned blank summary"
            );
        }

        GeminiUsageMetadata usage = response.usageMetadata();
        AiTokenUsage tokenUsage;
        if (usage == null) {
            tokenUsage = AiTokenUsage.missing();
        } else {
            tokenUsage = AiTokenUsage.providerReported(
                    Math.max(0, usage.promptTokenCount()),
                    Math.max(0, usage.candidatesTokenCount()),
                    Math.max(0, usage.totalTokenCount())
            );
        }

        return new AiSummarizationResponse(outputText, tokenUsage);
    }

    private String extractText(GeminiGenerateContentResponse response) {
        if (response.candidates() == null || response.candidates().isEmpty()) {
            return "";
        }

        return response.candidates().stream()
                .filter(candidate -> candidate != null)
                .map(GeminiCandidate::content)
                .filter(content -> content != null)
                .map(GeminiContent::parts)
                .filter(parts -> parts != null)
                .flatMap(List::stream)
                .filter(part -> part != null)
                .map(GeminiPart::text)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n\n"))
                .trim();
    }

    private AiClientException mapHttpException(RestClientResponseException ex, String modelName) {
        int statusCode = ex.getStatusCode().value();
        String body = ex.getResponseBodyAsString();
        String safeMessage = extractSafeErrorMessage(body);

        if (statusCode == 429) {
            return AiProviderExceptionSupport.providerRateLimited(
                    log,
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        if (statusCode == 401 || statusCode == 403 || statusCode >= 500) {
            return AiProviderExceptionSupport.providerUnavailable(
                    log,
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        if (statusCode >= 400) {
            return AiProviderExceptionSupport.providerBadRequest(
                    log,
                    AiProvider.GOOGLE_GEMINI,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        return AiProviderExceptionSupport.providerBadRequest(
                log,
                AiProvider.GOOGLE_GEMINI,
                modelName,
                statusCode,
                "Gemini request failed"
        );
    }

    private String extractSafeErrorMessage(String body) {
        if (body == null || body.isBlank()) {
            return "Gemini request failed";
        }

        try {
            GeminiErrorResponse errorResponse = objectMapper.readValue(body, GeminiErrorResponse.class);
            if (errorResponse.error() != null
                    && errorResponse.error().message() != null
                    && !errorResponse.error().message().isBlank()) {
                return truncate("Gemini request failed: " + errorResponse.error().message(), 300);
            }
        } catch (Exception ignored) {
            // Fall through to generic message.
        }

        return "Gemini request failed";
    }

    private String normalizedModelName(String model) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("model must not be blank");
        }

        String trimmedModel = model.trim();

        if (trimmedModel.startsWith("models/")) {
            return trimmedModel.substring("models/".length());
        }

        return trimmedModel;
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private void validateProperties(AiProperties.Gemini properties) {
        if (!properties.enabled()) {
            throw new IllegalStateException("Gemini client cannot be created when disabled");
        }
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new IllegalStateException("Gemini API key must be configured when provider is enabled");
        }
        if (properties.baseUrl() == null) {
            throw new IllegalStateException("Gemini base URL must be configured");
        }
        if (properties.timeout() == null || properties.timeout().isZero() || properties.timeout().isNegative()) {
            throw new IllegalStateException("Gemini timeout must be positive");
        }
    }
}
