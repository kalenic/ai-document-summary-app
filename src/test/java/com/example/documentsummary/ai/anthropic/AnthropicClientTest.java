package com.example.documentsummary.ai.anthropic;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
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

class AnthropicClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AnthropicRequestMapper requestMapper = new AnthropicRequestMapper();
    private CapturingExchange capturingExchange;
    private AnthropicClient client;

    @BeforeEach
    void setUp() {
        capturingExchange = new CapturingExchange();
        client = new AnthropicClient(
                WebClient.builder().exchangeFunction(capturingExchange),
                anthropicEnabledProperties(),
                requestMapper,
                objectMapper
        );
    }

    @Test
    void supportsOnlyAnthropicProvider() {
        assertThat(client.supports(AiProvider.ANTHROPIC)).isTrue();
        assertThat(client.supports(AiProvider.OPENAI)).isFalse();
        assertThat(client.supports(AiProvider.GOOGLE_GEMINI)).isFalse();
        assertThat(client.supports(null)).isFalse();
    }

    @Test
    void sendsRequestToMessagesEndpoint() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.method()).isEqualTo(HttpMethod.POST);
        assertThat(capturingExchange.capturedRequest.url().getPath()).isEqualTo("/v1/messages");
    }

    @Test
    void sendsXApiKeyHeader() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.headers().getFirst("x-api-key"))
                .isEqualTo("test-key");
    }

    @Test
    void sendsAnthropicVersionHeader() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.headers().getFirst("anthropic-version"))
                .isEqualTo("2023-06-01");
    }

    @Test
    void sendsJsonContentType() {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5);

        client.summarize(summarizationRequest());

        assertThat(capturingExchange.capturedRequest.headers().getContentType())
                .isEqualTo(MediaType.APPLICATION_JSON);
    }

    @Test
    void requestBodyContainsModelSystemMessagesAndMaxTokens() throws Exception {
        capturingExchange.responseSupplier = () -> successResponse("summary", 10, 5);

        client.summarize(summarizationRequest());

        var body = objectMapper.readTree(capturingExchange.capturedBody);
        assertThat(body.get("model").asText()).isEqualTo("claude-3-5-sonnet");
        assertThat(body.get("system").asText()).isEqualTo("system instruction");
        assertThat(body.get("max_tokens").asInt()).isEqualTo(2000);
        assertThat(body.get("messages")).hasSize(1);
        assertThat(body.get("messages").get(0).get("role").asText()).isEqualTo("user");
        assertThat(body.get("messages").get(0).get("content").asText())
                .isEqualTo("user instruction\n\nsource text");
    }

    @Test
    void mapsSuccessfulResponseToAiSummarizationResponse() {
        capturingExchange.responseSupplier = () -> successResponse("final summary", 100, 20);

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("final summary");
        assertThat(response.tokenUsage().inputTokens()).isEqualTo(100);
        assertThat(response.tokenUsage().outputTokens()).isEqualTo(20);
        assertThat(response.tokenUsage().totalTokens()).isEqualTo(120);
    }

    @Test
    void joinsMultipleTextContentBlocks() {
        capturingExchange.responseSupplier = () -> ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("""
                        {
                          "content": [
                            {"type": "text", "text": "part one"},
                            {"type": "text", "text": "part two"}
                          ],
                          "usage": {"input_tokens": 10, "output_tokens": 5}
                        }
                        """)
                .build();

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("part one\n\npart two");
    }

    @Test
    void ignoresNonTextContentBlocks() {
        capturingExchange.responseSupplier = () -> ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("""
                        {
                          "content": [
                            {"type": "image", "text": "ignored"},
                            {"type": "text", "text": "kept text"}
                          ],
                          "usage": {"input_tokens": 10, "output_tokens": 5}
                        }
                        """)
                .build();

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("kept text");
    }

    @Test
    void maps429ToAiClientRateLimitException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.TOO_MANY_REQUESTS,
                "{\"error\":{\"message\":\"rate limited\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientRateLimitException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void maps529ToAiClientUnavailableException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatusCode.valueOf(529),
                "{\"error\":{\"message\":\"overloaded\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void maps504ToAiClientUnavailableException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.GATEWAY_TIMEOUT,
                "{\"error\":{\"message\":\"timeout\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void maps5xxToAiClientUnavailableException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "{\"error\":{\"message\":\"server error\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void mapsOther4xxToAiGenerationException() {
        capturingExchange.responseSupplier = () -> errorResponse(
                HttpStatus.BAD_REQUEST,
                "{\"error\":{\"message\":\"bad request\"}}"
        );

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void blankOutputTextMapsToAiGenerationException() {
        capturingExchange.responseSupplier = () -> successResponse("  ", 10, 5);

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessage("Anthropic returned blank summary");
    }

    @Test
    void missingUsageMapsToZeroTokenUsage() {
        capturingExchange.responseSupplier = () -> ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("""
                        {
                          "content": [
                            {"type": "text", "text": "summary"}
                          ]
                        }
                        """)
                .build();

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.tokenUsage().inputTokens()).isZero();
        assertThat(response.tokenUsage().outputTokens()).isZero();
        assertThat(response.tokenUsage().totalTokens()).isZero();
    }

    private static ClientResponse successResponse(String outputText, int input, int output) {
        String json = """
                {
                  "content": [
                    {"type": "text", "text": "%s"}
                  ],
                  "usage": {
                    "input_tokens": %d,
                    "output_tokens": %d
                  }
                }
                """.formatted(outputText, input, output);
        return ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(json)
                .build();
    }

    private static ClientResponse errorResponse(HttpStatusCode status, String body) {
        return ClientResponse.create(status)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(body)
                .build();
    }

    private static AiSummarizationRequest summarizationRequest() {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                AiProvider.ANTHROPIC,
                "claude-3-5-sonnet",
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

    private static AiProperties anthropicEnabledProperties() {
        return new AiProperties(
                new AiProperties.Fake(false),
                new AiProperties.Providers(
                        new AiProperties.OpenAi(
                                false,
                                "",
                                URI.create("https://api.openai.com"),
                                Duration.ofSeconds(60)
                        ),
                        new AiProperties.Anthropic(
                                true,
                                "test-key",
                                URI.create("http://localhost:9999"),
                                Duration.ofSeconds(5),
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
        private Supplier<ClientResponse> responseSupplier = () -> successResponse("summary", 1, 1);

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
