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
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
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
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.providers.anthropic",
        name = "enabled",
        havingValue = "true"
)
public class AnthropicClient implements AiClient {

    private static final String MESSAGES_PATH = "/v1/messages";

    private final WebClient webClient;
    private final AiProperties.Anthropic properties;
    private final AnthropicRequestMapper requestMapper;
    private final ObjectMapper objectMapper;

    public AnthropicClient(
            WebClient.Builder webClientBuilder,
            AiProperties aiProperties,
            AnthropicRequestMapper requestMapper,
            ObjectMapper objectMapper
    ) {
        Objects.requireNonNull(webClientBuilder, "webClientBuilder must not be null");
        AiProperties nonNullAiProperties = Objects.requireNonNull(aiProperties, "aiProperties must not be null");

        this.properties = Objects.requireNonNull(
                nonNullAiProperties.providers().anthropic(),
                "anthropic provider properties must not be null"
        );

        this.requestMapper = Objects.requireNonNull(requestMapper, "requestMapper must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");

        validateProperties(this.properties);

        this.webClient = webClientBuilder
                .baseUrl(this.properties.baseUrl().toString())
                .defaultHeader("x-api-key", this.properties.apiKey())
                .defaultHeader("anthropic-version", this.properties.anthropicVersion())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public boolean supports(AiProvider provider) {
        return provider == AiProvider.ANTHROPIC;
    }

    @Override
    public AiSummarizationResponse summarize(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        AnthropicMessagesRequest anthropicRequest = requestMapper.toAnthropicRequest(nonNullRequest);

        try {
            AnthropicMessagesResponse response = webClient.post()
                    .uri(MESSAGES_PATH)
                    .bodyValue(anthropicRequest)
                    .retrieve()
                    .onStatus(
                            status -> status.value() == 429,
                            clientResponse -> mapError(clientResponse, AiClientRateLimitException.class)
                    )
                    .onStatus(
                            status -> status.value() == 529 || status.value() == 504,
                            clientResponse -> mapError(clientResponse, AiClientUnavailableException.class)
                    )
                    .onStatus(
                            HttpStatusCode::is5xxServerError,
                            clientResponse -> mapError(clientResponse, AiClientUnavailableException.class)
                    )
                    .onStatus(
                            HttpStatusCode::is4xxClientError,
                            clientResponse -> mapError(clientResponse, AiGenerationException.class)
                    )
                    .bodyToMono(AnthropicMessagesResponse.class)
                    .timeout(this.properties.timeout())
                    .block();

            return mapResponse(response);
        } catch (AiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiGenerationException("Anthropic summarization failed", ex);
        }
    }

    private AiSummarizationResponse mapResponse(AnthropicMessagesResponse response) {
        AnthropicMessagesResponse nonNullResponse =
                Objects.requireNonNull(response, "Anthropic response must not be null");

        if (nonNullResponse.error() != null) {
            throw new AiGenerationException(safeErrorMessage(nonNullResponse.error()));
        }

        String outputText = extractText(nonNullResponse);
        if (outputText == null || outputText.isBlank()) {
            throw new AiGenerationException("Anthropic returned blank summary");
        }

        AnthropicUsage usage = nonNullResponse.usage();
        AiTokenUsage tokenUsage;
        if (usage == null) {
            tokenUsage = new AiTokenUsage(0, 0, 0);
        } else {
            int inputTokens = Math.max(0, usage.inputTokens());
            int outputTokens = Math.max(0, usage.outputTokens());
            tokenUsage = new AiTokenUsage(inputTokens, outputTokens, inputTokens + outputTokens);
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
