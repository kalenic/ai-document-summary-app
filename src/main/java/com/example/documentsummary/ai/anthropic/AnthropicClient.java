package com.example.documentsummary.ai.anthropic;

import com.example.documentsummary.ai.anthropic.model.AnthropicContentBlock;
import com.example.documentsummary.ai.anthropic.model.AnthropicError;
import com.example.documentsummary.ai.anthropic.model.AnthropicErrorResponse;
import com.example.documentsummary.ai.anthropic.model.AnthropicMessagesRequest;
import com.example.documentsummary.ai.anthropic.model.AnthropicMessagesResponse;
import com.example.documentsummary.ai.anthropic.model.AnthropicUsage;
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
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.providers.anthropic",
        name = "enabled",
        havingValue = "true"
)
public class AnthropicClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(AnthropicClient.class);
    private static final String MESSAGES_PATH = "/v1/messages";

    private final RestClient restClient;
    private final AiProperties.Anthropic properties;
    private final AnthropicRequestMapper requestMapper;
    private final ObjectMapper objectMapper;

    public AnthropicClient(
            RestClient.Builder restClientBuilder,
            RestClientFactory restClientFactory,
            AiProperties aiProperties,
            AnthropicRequestMapper requestMapper,
            ObjectMapper objectMapper
    ) {
        Objects.requireNonNull(restClientBuilder, "restClientBuilder must not be null");
        RestClientFactory nonNullRestClientFactory =
                Objects.requireNonNull(restClientFactory, "restClientFactory must not be null");
        AiProperties nonNullAiProperties = Objects.requireNonNull(aiProperties, "aiProperties must not be null");

        this.properties = Objects.requireNonNull(
                nonNullAiProperties.providers().anthropic(),
                "anthropic provider properties must not be null"
        );

        this.requestMapper = Objects.requireNonNull(requestMapper, "requestMapper must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");

        validateProperties(this.properties);

        this.restClient = nonNullRestClientFactory.create(
                restClientBuilder,
                this.properties.baseUrl(),
                this.properties.timeout(),
                Map.of(
                        "x-api-key", this.properties.apiKey(),
                        "anthropic-version", this.properties.anthropicVersion(),
                        HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE
                )
        );
    }

    @Override
    public boolean supports(AiProvider provider) {
        return provider == AiProvider.ANTHROPIC;
    }

    @Override
    public AiSummarizationResponse summarize(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        AnthropicMessagesRequest anthropicRequest = Objects.requireNonNull(
                requestMapper.toAnthropicRequest(nonNullRequest),
                "anthropicRequest must not be null"
        );
        String modelName = nonNullRequest.processingPlan().profile().model();

        try {
            AnthropicMessagesResponse response = restClient.post()
                    .uri(MESSAGES_PATH)
                    .body(anthropicRequest)
                    .retrieve()
                    .body(AnthropicMessagesResponse.class);

            return mapResponse(response, modelName);
        } catch (RestClientResponseException ex) {
            throw mapHttpException(ex, modelName);
        } catch (AiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiGenerationException(
                    "Anthropic summarization failed",
                    ex,
                    AiProvider.ANTHROPIC,
                    modelName,
                    null,
                    AiProviderFailureReason.UNKNOWN
            );
        }
    }

    private AiSummarizationResponse mapResponse(AnthropicMessagesResponse response, String modelName) {
        AnthropicMessagesResponse nonNullResponse =
                Objects.requireNonNull(response, "Anthropic response must not be null");

        if (nonNullResponse.error() != null) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.ANTHROPIC,
                    modelName,
                    safeErrorMessage(nonNullResponse.error())
            );
        }

        String outputText = extractText(nonNullResponse);
        if (outputText == null || outputText.isBlank()) {
            throw AiProviderExceptionSupport.unexpectedResponse(
                    AiProvider.ANTHROPIC,
                    modelName,
                    "Anthropic returned blank summary"
            );
        }

        AnthropicUsage usage = nonNullResponse.usage();
        AiTokenUsage tokenUsage;
        if (usage == null) {
            tokenUsage = AiTokenUsage.missing();
        } else {
            int inputTokens = Math.max(0, usage.inputTokens());
            int outputTokens = Math.max(0, usage.outputTokens());
            tokenUsage = AiTokenUsage.providerReported(inputTokens, outputTokens, inputTokens + outputTokens);
        }

        return new AiSummarizationResponse(outputText, tokenUsage);
    }

    private String extractText(AnthropicMessagesResponse response) {
        if (response.content() == null || response.content().isEmpty()) {
            return "";
        }

        return response.content().stream()
                .filter(block -> block != null && "text".equals(block.type()))
                .map(AnthropicContentBlock::text)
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
                    AiProvider.ANTHROPIC,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        if (statusCode == 401 || statusCode == 403 || statusCode == 529 || statusCode == 504 || statusCode >= 500) {
            return AiProviderExceptionSupport.providerUnavailable(
                    log,
                    AiProvider.ANTHROPIC,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        if (statusCode >= 400) {
            return AiProviderExceptionSupport.providerBadRequest(
                    log,
                    AiProvider.ANTHROPIC,
                    modelName,
                    statusCode,
                    safeMessage
            );
        }

        return AiProviderExceptionSupport.providerBadRequest(
                log,
                AiProvider.ANTHROPIC,
                modelName,
                statusCode,
                "Anthropic request failed"
        );
    }

    private String extractSafeErrorMessage(String body) {
        if (body == null || body.isBlank()) {
            return "Anthropic request failed";
        }

        try {
            AnthropicErrorResponse errorResponse = objectMapper.readValue(body, AnthropicErrorResponse.class);
            if (errorResponse.error() != null
                    && errorResponse.error().message() != null
                    && !errorResponse.error().message().isBlank()) {
                return truncate("Anthropic request failed: " + errorResponse.error().message(), 300);
            }
        } catch (Exception ignored) {
            // Fall through to generic message.
        }

        return "Anthropic request failed";
    }

    private String safeErrorMessage(AnthropicError error) {
        if (error.message() == null || error.message().isBlank()) {
            return "Anthropic request failed";
        }
        return truncate("Anthropic request failed: " + error.message(), 300);
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private void validateProperties(AiProperties.Anthropic properties) {
        if (!properties.enabled()) {
            throw new IllegalStateException("Anthropic client cannot be created when disabled");
        }
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new IllegalStateException("Anthropic API key must be configured when provider is enabled");
        }
        if (properties.baseUrl() == null) {
            throw new IllegalStateException("Anthropic base URL must be configured");
        }
        if (properties.timeout() == null || properties.timeout().isZero() || properties.timeout().isNegative()) {
            throw new IllegalStateException("Anthropic timeout must be positive");
        }
        if (properties.anthropicVersion() == null || properties.anthropicVersion().isBlank()) {
            throw new IllegalStateException("Anthropic version must be configured");
        }
    }
}
