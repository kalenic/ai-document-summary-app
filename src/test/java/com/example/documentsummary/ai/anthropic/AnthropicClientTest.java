package com.example.documentsummary.ai.anthropic;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.ai.support.MockRestClientFactory;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.config.AiProperties;
import com.example.documentsummary.job.model.AiSelectionType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AnthropicClientTest {

    private static final String MESSAGES_URL = "http://localhost:9999/v1/messages";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AnthropicRequestMapper requestMapper = new AnthropicRequestMapper();
    private MockRestServiceServer server;
    private AnthropicClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AnthropicClient(
                builder,
                new MockRestClientFactory(),
                anthropicEnabledProperties(),
                requestMapper,
                objectMapper
        );
    }

    @AfterEach
    void verifyServer() {
        server.verify();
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
        stubSuccess("summary", 10, 5);

        client.summarize(summarizationRequest());
    }

    @Test
    void sendsXApiKeyHeader() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-api-key", "test-key"))
                .andRespond(withSuccess(successJson("summary", 10, 5), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void sendsAnthropicVersionHeader() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andRespond(withSuccess(successJson("summary", 10, 5), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void sendsJsonContentType() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess(successJson("summary", 10, 5), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void requestBodyContainsModelSystemMessagesAndMaxTokens() throws Exception {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String body = ((MockClientHttpRequest) request).getBodyAsString();
                    var json = objectMapper.readTree(body);
                    assertThat(json.get("model").asText()).isEqualTo("claude-3-5-sonnet");
                    assertThat(json.get("system").asText()).isEqualTo("system instruction");
                    assertThat(json.get("max_tokens").asInt()).isEqualTo(2000);
                    assertThat(json.get("messages")).hasSize(1);
                    assertThat(json.get("messages").get(0).get("role").asText()).isEqualTo("user");
                    assertThat(json.get("messages").get(0).get("content").asText())
                            .isEqualTo("user instruction\n\nsource text");
                })
                .andRespond(withSuccess(successJson("summary", 10, 5), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void mapsSuccessfulResponseToAiSummarizationResponse() {
        stubSuccess("final summary", 100, 20);

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("final summary");
        assertThat(response.tokenUsage().inputTokens()).isEqualTo(100);
        assertThat(response.tokenUsage().outputTokens()).isEqualTo(20);
        assertThat(response.tokenUsage().totalTokens()).isEqualTo(120);
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }

    @Test
    void joinsMultipleTextContentBlocks() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "content": [
                            {"type": "text", "text": "part one"},
                            {"type": "text", "text": "part two"}
                          ],
                          "usage": {"input_tokens": 10, "output_tokens": 5}
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("part one\n\npart two");
    }

    @Test
    void ignoresNonTextContentBlocks() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "content": [
                            {"type": "image", "text": "ignored"},
                            {"type": "text", "text": "kept text"}
                          ],
                          "usage": {"input_tokens": 10, "output_tokens": 5}
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("kept text");
    }

    @Test
    void maps429ToAiClientRateLimitException() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"rate limited\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientRateLimitException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void maps529ToAiClientUnavailableException() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatusCode.valueOf(529))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"overloaded\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void maps504ToAiClientUnavailableException() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"timeout\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void maps5xxToAiClientUnavailableException() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"server error\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void mapsOther4xxToAiGenerationException() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"bad request\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessageContaining("Anthropic request failed");
    }

    @Test
    void blankOutputTextMapsToAiGenerationException() {
        stubSuccess("  ", 10, 5);

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessage("Anthropic returned blank summary");
    }

    @Test
    void missingUsageMapsToZeroTokenUsage() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "content": [
                            {"type": "text", "text": "summary"}
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.tokenUsage().inputTokens()).isZero();
        assertThat(response.tokenUsage().outputTokens()).isZero();
        assertThat(response.tokenUsage().totalTokens()).isZero();
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.MISSING);
    }

    private void stubSuccess(String outputText, int input, int output) {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(successJson(outputText, input, output), MediaType.APPLICATION_JSON));
    }

    private static String successJson(String outputText, int input, int output) {
        return """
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
                        ),
                        new AiProperties.Gemini(
                                false,
                                "",
                                URI.create("https://generativelanguage.googleapis.com"),
                                Duration.ofSeconds(60)
                        )
                ),
                new AiProperties.ModeSelection(50_000, 150_000),
                List.of()
        );
    }
}
