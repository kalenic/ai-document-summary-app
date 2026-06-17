package com.example.documentsummary.ai.openai;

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

class OpenAiClientTest {

    private static final String RESPONSES_URL = "http://localhost:9999/v1/responses";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final OpenAiRequestMapper requestMapper = new OpenAiRequestMapper();
    private MockRestServiceServer server;
    private OpenAiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OpenAiClient(
                builder,
                new MockRestClientFactory(),
                openAiEnabledProperties(),
                requestMapper,
                objectMapper
        );
    }

    @AfterEach
    void verifyServer() {
        server.verify();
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
        stubSuccess("summary", 10, 5, 15);

        client.summarize(summarizationRequest());
    }

    @Test
    void sendsAuthorizationBearerHeader() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-key"))
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void sendsJsonContentType() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void requestBodyContainsModelInstructionsInputAndMaxOutputTokens() throws Exception {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String body = ((MockClientHttpRequest) request).getBodyAsString();
                    var json = objectMapper.readTree(body);
                    assertThat(json.get("model").asText()).isEqualTo("gpt-4o-mini");
                    assertThat(json.get("instructions").asText()).isEqualTo("system instruction");
                    assertThat(json.get("input").asText()).isEqualTo("user instruction\n\nsource text");
                    assertThat(json.get("max_output_tokens").asInt()).isEqualTo(2000);
                })
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest());
    }

    @Test
    void mapsSuccessfulResponseToAiSummarizationResponse() {
        stubSuccess("final summary", 100, 20, 120);

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.summaryText()).isEqualTo("final summary");
        assertThat(response.tokenUsage().inputTokens()).isEqualTo(100);
        assertThat(response.tokenUsage().outputTokens()).isEqualTo(20);
        assertThat(response.tokenUsage().totalTokens()).isEqualTo(120);
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }

    @Test
    void providerReportedTotalGreaterThanInputPlusOutputIsAccepted() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(successJson("summary", 100, 20, 150), MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.tokenUsage().totalTokens()).isEqualTo(150);
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }

    @Test
    void maps429ToAiClientRateLimitException() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"rate limited\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientRateLimitException.class)
                .hasMessageContaining("OpenAI request failed");
    }

    @Test
    void maps5xxToAiClientUnavailableException() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"server error\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiClientUnavailableException.class)
                .hasMessageContaining("OpenAI request failed");
    }

    @Test
    void mapsOther4xxToAiGenerationException() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"bad request\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessageContaining("OpenAI request failed");
    }

    @Test
    void blankOutputTextMapsToAiGenerationException() {
        stubSuccess("  ", 10, 5, 15);

        assertThatThrownBy(() -> client.summarize(summarizationRequest()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessage("OpenAI returned blank summary");
    }

    @Test
    void missingUsageMapsToZeroTokenUsage() {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"output_text\":\"summary\"}", MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest());

        assertThat(response.tokenUsage().inputTokens()).isZero();
        assertThat(response.tokenUsage().outputTokens()).isZero();
        assertThat(response.tokenUsage().totalTokens()).isZero();
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.MISSING);
    }

    private void stubSuccess(String outputText, int input, int output, int total) {
        server.expect(requestTo(RESPONSES_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(successJson(outputText, input, output, total), MediaType.APPLICATION_JSON));
    }

    private static String successJson(String outputText, int input, int output, int total) {
        return """
                {
                  "output_text": "%s",
                  "usage": {
                    "input_tokens": %d,
                    "output_tokens": %d,
                    "total_tokens": %d
                  }
                }
                """.formatted(outputText, input, output, total);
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
