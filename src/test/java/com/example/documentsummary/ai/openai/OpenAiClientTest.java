package com.example.documentsummary.ai.openai;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.config.AiProperties;
import com.example.documentsummary.job.model.AiSelectionType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.reactive.MockClientHttpRequest;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final OpenAiRequestMapper requestMapper = new OpenAiRequestMapper();
    private CapturingExchange capturingExchange;
    private OpenAiClient client;

    @BeforeEach
    void setUp() {
        capturingExchange = new CapturingExchange();
        client = new OpenAiClient(
                WebClient.builder().exchangeFunction(capturingExchange),
                openAiEnabledProperties(),
                requestMapper,
                objectMapper
        );
    }

    @Test
    void supportsOnlyOpenAiProvider() {
        assertThat(client.supports(AiProvider.OPENAI)).isTrue();
        assertThat(client.supports(AiProvider.ANTHROPIC)).isFalse();
        assertThat(client.supports(AiProvider.GOOGLE_GEMINI)).isFalse();
        assertThat(client.supports(null)).isFalse();
    }

    @Test
    void sendsRequestToResponsesEndpoint() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5, 15);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.method()).isEqualTo(HttpMethod.POST);
        assertThat(capturingExchange.capturedRequest.url().getPath()).isEqualTo("/v1/responses");
    }

    @Test
    void sendsAuthorizationBearerHeader() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5, 15);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.headers().getFirst(HttpHeaders.AUTHORIZATION))
                .isEqualTo("Bearer test-key");
    }

    @Test
    void sendsJsonContentType() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5, 15);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.headers().getContentType())
                .isEqualTo(MediaType.APPLICATION_JSON);
    }

    @Test
    void requestBodyContainsModelInstructionsInputAndMaxOutputTokens() throws Exception {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5, 15);

        client.summarize(summarizationRequest());

        var body = objectMapper.readTree(capturingExchange.capturedBody);
        assertThat(body.get("model").asText()).isEqualTo("gpt-4o-mini");
        assertThat(body.get("instructions").asText()).isEqualTo("system instruction");
        assertThat(body.get("input").asText()).isEqualTo("user instruction\n\nsource text");
        assertThat(body.get("max_output_tokens").asInt()).isEqualTo(2000);
    }

    @Test
    void mapsSuccessfulResponseToAiSummarizationResponse() {
        capturingExchange.responseSupplier = () -> successResponse("final summary", 100, 20, 120);

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("final summary");
        assertThat(response.tokenUsage().inputTokens()).isEqualTo(100);
        assertThat(response.tokenUsage().outputTokens()).isEqualTo(20);
        assertThat(response.tokenUsage().totalTokens()).isEqualTo(120);
    }

    @Test
    void maps429ToAiClientRateLimitException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.TOO_MANY_REQUESTS,
                "{\"error\":{\"message\":\"rate limited\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientRateLimitException.class)
                .hasMessageContaining("OpenAI request failed");
    }

    @Test
    void maps5xxToAiClientUnavailableException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "{\"error\":{\"message\":\"server error\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("OpenAI request failed");
    }

    @Test
    void mapsOther4xxToAiGenerationException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.BAD_REQUEST,
                "{\"error\":{\"message\":\"bad request\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessageContaining("OpenAI request failed");
    }

    @Test
    void blankOutputTextMapsToAiGenerationException() {
        capturingExchange.responseSupplier = () -> successResponse("  ", 10, 5, 15);

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessage("OpenAI returned blank summary");
    }

    @Test
    void missingUsageMapsToZeroTokenUsage() {
        capturingExchange.responseSupplier = () -> ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("{\"output_text\":\"summary\"}")
                .build();

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.tokenUsage().inputTokens()).isZero();
        assertThat(response.tokenUsage().outputTokens()).isZero();
        assertThat(response.tokenUsage().totalTokens()).isZero();
    }

    private static ClientResponse successResponse(String outputText, int input, int output, int total) {
        String json = """
                {
                  "output_text": "%s",
                  "usage": {
                    "input_tokens": %d,
                    "output_tokens": %d,
                    "total_tokens": %d
                  }
                }
                """.formatted(outputText, input, output, total);
        return ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(json)
                .build();
    }

    private static ClientResponse errorResponse(HttpStatus status, String body) {
        return ClientResponse.create(status)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(body)
                .build();
    }

    private static AiSummarizationRequest summarizationRequest() {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                AiProvider.OPENAI,
                "gpt-4o-mini",
                120_000,
                2_000,
                12_000,
                300,
                1,
                true
        );
        AiProcessingPlan plan = new AiProcessingPlan(
                AiSummaryMode.STANDARD,
                AiSelectionType.AUTO,
                profile,
                new ChunkingPlan(12_000, 300, 100, 120)
        );
        AiPrompt prompt = new AiPrompt("system instruction", "user instruction", "source text");
        return new AiSummarizationRequest(
                plan,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                prompt,
                null,
                null
        );
    }

    private static AiProperties openAiEnabledProperties() {
        return new AiProperties(
                new AiProperties.Fake(false),
                new AiProperties.Providers(
                        new AiProperties.OpenAi(
                                true,
                                "test-key",
                                URI.create("http://localhost:9999"),
                                Duration.ofSeconds(5)
                        ),
                        new AiProperties.Anthropic(
                                false,
                                "",
                                URI.create("https://api.anthropic.com"),
                                Duration.ofSeconds(60),
                                "2023-06-01"
                        )
                ),
                new AiProperties.ModeSelection(50_000, 150_000),
                List.of()
        );
    }

    private static final class CapturingExchange implements ExchangeFunction {
        private final AtomicReference<ClientRequest> capturedRequestRef = new AtomicReference<>();
        private final AtomicReference<String> capturedBodyRef = new AtomicReference<>("");
        private Supplier<ClientResponse> responseSupplier = () -> successResponse("summary", 1, 1, 2);

        private ClientRequest capturedRequest;
        private String capturedBody;

        @Override
        public Mono<ClientResponse> exchange(ClientRequest request) {
            capturedRequest = request;
            capturedRequestRef.set(request);
            MockClientHttpRequest mockRequest = new MockClientHttpRequest(request.method(), request.url());
            mockRequest.setWriteHandler(bodyFlux -> DataBufferUtils.join(bodyFlux)
                    .doOnNext(dataBuffer -> {
                        byte[] bytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bytes);
                        DataBufferUtils.release(dataBuffer);
                        capturedBody = new String(bytes, StandardCharsets.UTF_8);
                        capturedBodyRef.set(capturedBody);
                    })
                    .then());
            return request.writeTo(mockRequest, ExchangeStrategies.withDefaults())
                    .then(Mono.fromSupplier(() -> responseSupplier.get()));
        }
    }
}
