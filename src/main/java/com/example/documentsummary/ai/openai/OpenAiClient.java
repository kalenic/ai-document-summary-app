package com.example.documentsummary.ai.openai;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.exception.AiClientException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.exception.AiProviderExceptionSupport;
import com.example.documentsummary.ai.exception.AiProviderFailureReason;
import com.example.documentsummary.ai.http.RestClientFactory;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.openai.model.OpenAiError;
import com.example.documentsummary.ai.openai.model.OpenAiErrorResponse;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesRequest;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesResponse;
import com.example.documentsummary.ai.openai.model.OpenAiUsage;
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

import java.util.Map;
import java.util.Objects;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.providers.openai",
        name = "enabled",
        havingValue = "true"
)
public class OpenAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiClient.class);
    private static final String RESPONSES_PATH = "/v1/responses";

    private final RestClient restClient;
    private final AiProperties.OpenAi properties;
    private final OpenAiRequestMapper requestMapper;
    private final ObjectMapper objectMapper;

    public OpenAiClient(
            RestClient.Builder restClientBuilder,
            RestClientFactory restClientFactory,
            AiProperties aiProperties,
            OpenAiRequestMapper requestMapper,
            ObjectMapper objectMapper
    ) {
        Objects.requireNonNull(restClientBuilder, "restClientBuilder must not be null");
        RestClientFactory nonNullRestClientFactory =
                Objects.requireNonNull(restClientFactory, "restClientFactory must not be null");
        AiProperties nonNullAiProperties = Objects.requireNonNull(aiProperties, "aiProperties must not be null");

        this.properties = Objects.requireNonNull(
                nonNullAiProperties.providers().openai(),
                "openai provider properties must not be null"
        );

        this.requestMapper = Objects.requireNonNull(requestMapper, "requestMapper must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");

        validateProperties(this.properties);

        this.restClient = nonNullRestClientFactory.create(
                restClientBuilder,
                this.properties.baseUrl(),
                this.properties.timeout(),
                Map.of(
                        HttpHeaders.AUTHORIZATION, "Bearer " + this.properties.apiKey(),
                        HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE
                )
        );
    }

    @Override
    public boolean supports(AiProvider provider) {
        return provider == AiProvider.OPENAI;
    }

    @Override
    public AiSummarizationResponse summarize(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        OpenAiResponsesRequest openAiRequest = Objects.requireNonNull(
                requestMapper.toOpenAiRequest(nonNullRequest),
                "openAiRequest must not be null"
        );
        String modelName = nonNullRequest.processingPlan().profile().model();

        try {
            OpenAiResponsesResponse response = restClient.post()
                    .uri(RESPONSES_PATH)
                    .body(openAiRequest)
                    .retrieve()
                    .body(OpenAiResponsesResponse.class);

            return mapResponse(response, modelName);
        } catch (RestClientResponseException ex) {
            throw mapHttpException(ex, modelName);
        } catch (AiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiGenerationException(
                    "OpenAI summarization failed",
                    ex,
                    AiProvider.OPENAI,
                    modelName,
                    null,
                    AiProviderFailureReason.UNKNOWN
            );
        }
    }

    private AiSummarizationResponse mapResponse(OpenAiResponsesResponse response, String modelName) {
        OpenAiResponsesResponse nonNullResponse =
                Objects.requireNonNull(response, "OpenAI response must not be null");

        if (nonNullResponse.error() != null) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.OPENAI,
                    modelName,
                    safeErrorMessage(nonNullResponse.error())
            );
        }

        String outputText = nonNullResponse.outputText();
        if (outputText == null || outputText.isBlank()) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.OPENAI,
                    modelName,
                    "OpenAI returned blank summary"
            );
        }

        OpenAiUsage usage = nonNullResponse.usage();
        AiTokenUsage tokenUsage;
        if (usage == null) {
            tokenUsage = AiTokenUsage.missing();
        } else {
            tokenUsage = AiTokenUsage.providerReported(
                    Math.max(0, usage.inputTokens()),
                    Math.max(0, usage.outputTokens()),
                    Math.max(0, usage.totalTokens())
            );
        }

        return new AiSummarizationResponse(outputText, tokenUsage);
    }

    private AiClientException mapHttpException(RestClientResponseException ex, String modelName) {
        int statusCode = ex.getStatusCode().value();
        String body = ex.getResponseBodyAsString();
        String safeMessage = extractSafeErrorMessage(body);

        if (statusCode == 429) {
            return AiProviderExceptionSupport.providerRateLimited(
                    log,
                    AiProvider.OPENAI,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        if (statusCode == 401 || statusCode == 403 || statusCode >= 500) {
            return AiProviderExceptionSupport.providerUnavailable(
                    log,
                    AiProvider.OPENAI,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        if (statusCode >= 400) {
            return AiProviderExceptionSupport.providerBadRequest(
                    log,
                    AiProvider.OPENAI,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        return AiProviderExceptionSupport.providerBadRequest(
                log,
                AiProvider.OPENAI,
                modelName,
                statusCode,
                "OpenAI request failed"
        );
    }

    private String extractSafeErrorMessage(String body) {
        if (body == null || body.isBlank()) {
            return "OpenAI request failed";
        }

        try {
            OpenAiErrorResponse errorResponse = objectMapper.readValue(body, OpenAiErrorResponse.class);
            if (errorResponse.error() != null && errorResponse.error().message() != null
                    && !errorResponse.error().message().isBlank()) {
                return truncate("OpenAI request failed: " + errorResponse.error().message(), 300);
            }
        } catch (Exception ignored) {
            // Fall through to generic message.
        }

        return "OpenAI request failed";
    }

    private String safeErrorMessage(OpenAiError error) {
        if (error.message() == null || error.message().isBlank()) {
            return "OpenAI request failed";
        }
        return truncate("OpenAI request failed: " + error.message(), 300);
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private void validateProperties(AiProperties.OpenAi properties) {
        if (!properties.enabled()) {
            throw new IllegalStateException("OpenAI client cannot be created when disabled");
        }
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new IllegalStateException("OpenAI API key must be configured when provider is enabled");
        }
        if (properties.baseUrl() == null) {
            throw new IllegalStateException("OpenAI base URL must be configured");
        }
        if (properties.timeout() == null || properties.timeout().isZero() || properties.timeout().isNegative()) {
            throw new IllegalStateException("OpenAI timeout must be positive");
        }
    }
}
