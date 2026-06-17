package com.example.documentsummary.ai.openai;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.exception.AiClientException;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.openai.model.OpenAiError;
import com.example.documentsummary.ai.openai.model.OpenAiErrorResponse;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesRequest;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesResponse;
import com.example.documentsummary.ai.openai.model.OpenAiUsage;
import com.example.documentsummary.config.AiProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Objects;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.providers.openai",
        name = "enabled",
        havingValue = "true"
)
public class OpenAiClient implements AiClient {

    private static final String RESPONSES_PATH = "/v1/responses";

    private final WebClient webClient;
    private final AiProperties.OpenAi properties;
    private final OpenAiRequestMapper requestMapper;
    private final ObjectMapper objectMapper;

    public OpenAiClient(
            WebClient.Builder webClientBuilder,
            AiProperties aiProperties,
            OpenAiRequestMapper requestMapper,
            ObjectMapper objectMapper
    ) {
        Objects.requireNonNull(webClientBuilder, "webClientBuilder must not be null");
        AiProperties nonNullAiProperties = Objects.requireNonNull(aiProperties, "aiProperties must not be null");

        this.properties = Objects.requireNonNull(
                nonNullAiProperties.providers().openai(),
                "openai provider properties must not be null"
        );

        this.requestMapper = Objects.requireNonNull(requestMapper, "requestMapper must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");

        validateProperties(this.properties);

        this.webClient = webClientBuilder
                .baseUrl(this.properties.baseUrl().toString())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + this.properties.apiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public boolean supports(AiProvider provider) {
        return provider == AiProvider.OPENAI;
    }

    @Override
    public AiSummarizationResponse summarize(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        OpenAiResponsesRequest openAiRequest = requestMapper.toOpenAiRequest(nonNullRequest);

        try {
            OpenAiResponsesResponse response = webClient.post()
                    .uri(RESPONSES_PATH)
                    .bodyValue(openAiRequest)
                    .retrieve()
                    .onStatus(
                            status -> status.value() == 429,
                            clientResponse -> mapError(clientResponse, AiClientRateLimitException.class)
                    )
                    .onStatus(
                            HttpStatusCode::is5xxServerError,
                            clientResponse -> mapError(clientResponse, AiClientUnavailableException.class)
                    )
                    .onStatus(
                            HttpStatusCode::is4xxClientError,
                            clientResponse -> mapError(clientResponse, AiGenerationException.class)
                    )
                    .bodyToMono(OpenAiResponsesResponse.class)
                    .timeout(this.properties.timeout())
                    .block();

            return mapResponse(response);
        } catch (AiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiGenerationException("OpenAI summarization failed", ex);
        }
    }

    private AiSummarizationResponse mapResponse(OpenAiResponsesResponse response) {
        OpenAiResponsesResponse nonNullResponse =
                Objects.requireNonNull(response, "OpenAI response must not be null");

        if (nonNullResponse.error() != null) {
            throw new AiGenerationException(safeErrorMessage(nonNullResponse.error()));
        }

        String outputText = nonNullResponse.outputText();
        if (outputText == null || outputText.isBlank()) {
            throw new AiGenerationException("OpenAI returned blank summary");
        }

        OpenAiUsage usage = nonNullResponse.usage();
        AiTokenUsage tokenUsage;
        if (usage == null) {
            tokenUsage = new AiTokenUsage(0, 0, 0);
        } else {
            tokenUsage = new AiTokenUsage(
                    Math.max(0, usage.inputTokens()),
                    Math.max(0, usage.outputTokens()),
                    Math.max(0, usage.totalTokens())
            );
        }

        return new AiSummarizationResponse(outputText, tokenUsage);
    }

    private Mono<? extends Throwable> mapError(
            ClientResponse clientResponse,
            Class<? extends AiClientException> exceptionType
    ) {
        return clientResponse.bodyToMono(String.class)
                .defaultIfEmpty("")
                .flatMap(body -> Mono.error(createException(exceptionType, body)));
    }

    private AiClientException createException(
            Class<? extends AiClientException> exceptionType,
            String body
    ) {
        String safeMessage = extractSafeErrorMessage(body);

        if (exceptionType == AiClientRateLimitException.class) {
            return new AiClientRateLimitException(safeMessage);
        }

        if (exceptionType == AiClientUnavailableException.class) {
            return new AiClientUnavailableException(safeMessage);
        }

        return new AiGenerationException(safeMessage);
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
