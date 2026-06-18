package com.example.documentsummary.ai.gemini;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.exception.AiProviderFailureReason;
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

class GeminiClientTest {

    private static final String GENERATE_CONTENT_URL =
            "http://localhost:9999/v1beta/models/gemini-3.5-flash:generateContent";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GeminiRequestMapper requestMapper = new GeminiRequestMapper();
    private MockRestServiceServer server;
    private GeminiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiClient(
                builder,
                new MockRestClientFactory(),
                geminiEnabledProperties(),
                requestMapper,
                objectMapper
        );
    }

    @AfterEach
    void verifyServer() {
        server.verify();
    }

    @Test
    void supportsOnlyGoogleGeminiProvider() {
        assertThat(client.supports(AiProvider.GOOGLE_GEMINI)).isTrue();
        assertThat(client.supports(AiProvider.OPENAI)).isFalse();
        assertThat(client.supports(AiProvider.ANTHROPIC)).isFalse();
        assertThat(client.supports(null)).isFalse();
    }

    @Test
    void sendsRequestToGenerateContentEndpoint() {
        stubSuccess("summary", 10, 5, 15);

        client.summarize(summarizationRequest("gemini-3.5-flash"));
    }

    @Test
    void normalizesModelsPrefixInModelPath() {
        server.expect(requestTo(
                        "http://localhost:9999/v1beta/models/gemini-3.5-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest("models/gemini-3.5-flash"));
    }

    @Test
    void sendsXGoogApiKeyHeader() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest("gemini-3.5-flash"));
    }

    @Test
    void sendsJsonContentType() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest("gemini-3.5-flash"));
    }

    @Test
    void requestBodyContainsSystemInstructionContentsAndGenerationConfig() throws Exception {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String body = ((MockClientHttpRequest) request).getBodyAsString();
                    var json = objectMapper.readTree(body);
                    assertThat(json.get("systemInstruction").get("parts").get(0).get("text").asText())
                            .isEqualTo("system instruction");
                    assertThat(json.get("contents")).hasSize(1);
                    assertThat(json.get("contents").get(0).get("role").asText()).isEqualTo("user");
                    assertThat(json.get("contents").get(0).get("parts").get(0).get("text").asText())
                            .isEqualTo("user instruction\n\nsource text");
                    assertThat(json.get("generationConfig").get("maxOutputTokens").asInt()).isEqualTo(2000);
                })
                .andRespond(withSuccess(successJson("summary", 10, 5, 15), MediaType.APPLICATION_JSON));

        client.summarize(summarizationRequest("gemini-3.5-flash"));
    }

    @Test
    void mapsSuccessfulResponseToAiSummarizationResponse() {
        stubSuccess("Summary text", 100, 20, 120);

        AiSummarizationResponse response = client.summarize(summarizationRequest("gemini-3.5-flash"));

        assertThat(response.summaryText()).isEqualTo("Summary text");
        assertThat(response.tokenUsage().inputTokens()).isEqualTo(100);
        assertThat(response.tokenUsage().outputTokens()).isEqualTo(20);
        assertThat(response.tokenUsage().totalTokens()).isEqualTo(120);
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }

    @Test
    void providerReportedTotalGreaterThanPromptPlusCandidateTokensIsAccepted() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "candidates": [
                            {
                              "content": {
                                "parts": [
                                  {"text": "Summary text"}
                                ]
                              }
                            }
                          ],
                          "usageMetadata": {
                            "promptTokenCount": 100,
                            "candidatesTokenCount": 20,
                            "totalTokenCount": 150
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest("gemini-3.5-flash"));

        assertThat(response.tokenUsage().totalTokens()).isEqualTo(150);
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
    }

    @Test
    void joinsMultipleCandidateTextParts() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "candidates": [
                            {
                              "content": {
                                "parts": [
                                  {"text": "part one"}
                                ]
                              }
                            },
                            {
                              "content": {
                                "parts": [
                                  {"text": "part two"}
                                ]
                              }
                            }
                          ],
                          "usageMetadata": {
                            "promptTokenCount": 10,
                            "candidatesTokenCount": 5,
                            "totalTokenCount": 15
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest("gemini-3.5-flash"));

        assertThat(response.summaryText()).isEqualTo("part one\n\npart two");
    }

    @Test
    void ignoresBlankTextParts() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "candidates": [
                            {
                              "content": {
                                "parts": [
                                  {"text": "   "},
                                  {"text": "kept text"}
                                ]
                              }
                            }
                          ],
                          "usageMetadata": {
                            "promptTokenCount": 10,
                            "candidatesTokenCount": 5,
                            "totalTokenCount": 15
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest("gemini-3.5-flash"));

        assertThat(response.summaryText()).isEqualTo("kept text");
    }

    @Test
    void maps429ToAiClientRateLimitException() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {
                                  "error": {
                                    "code": 429,
                                    "message": "Resource exhausted",
                                    "status": "RESOURCE_EXHAUSTED"
                                  }
                                }
                                """));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiClientRateLimitException.class, ex -> {
                    assertThat(ex).hasMessageContaining("Gemini request failed");
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.PROVIDER_RATE_LIMITED);
                    assertThat(ex.httpStatus()).isEqualTo(429);
                    assertThat(ex.provider()).isEqualTo(AiProvider.GOOGLE_GEMINI);
                    assertThat(ex.model()).isEqualTo("gemini-3.5-flash");
                });
    }

    @Test
    void maps401ToAiClientUnavailableException() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"unauthorized\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiClientUnavailableException.class, ex -> {
                    assertThat(ex).hasMessageContaining("Gemini request failed");
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.AUTHENTICATION_OR_PERMISSION_FAILED);
                    assertThat(ex.httpStatus()).isEqualTo(401);
                    assertThat(ex.reason()).isNotEqualTo(AiProviderFailureReason.CLIENT_NOT_CONFIGURED);
                });
    }

    @Test
    void maps403ToAiClientUnavailableException() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"forbidden\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiClientUnavailableException.class, ex -> {
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.AUTHENTICATION_OR_PERMISSION_FAILED);
                    assertThat(ex.httpStatus()).isEqualTo(403);
                });
    }

    @Test
    void maps503ToProviderUnavailableNotClientNotConfigured() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {
                                  "error": {
                                    "code": 503,
                                    "message": "This model is currently experiencing high demand.",
                                    "status": "UNAVAILABLE"
                                  }
                                }
                                """));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiClientUnavailableException.class, ex -> {
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.PROVIDER_UNAVAILABLE);
                    assertThat(ex.httpStatus()).isEqualTo(503);
                    assertThat(ex.provider()).isEqualTo(AiProvider.GOOGLE_GEMINI);
                    assertThat(ex.model()).isEqualTo("gemini-3.5-flash");
                    assertThat(ex.reason()).isNotEqualTo(AiProviderFailureReason.CLIENT_NOT_CONFIGURED);
                });
    }

    @Test
    void maps5xxToAiClientUnavailableException() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"server error\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiClientUnavailableException.class, ex -> {
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.PROVIDER_UNAVAILABLE);
                    assertThat(ex.httpStatus()).isEqualTo(500);
                });
    }

    @Test
    void mapsOther4xxToAiGenerationException() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"bad request\"}}"));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiGenerationException.class, ex -> {
                    assertThat(ex).hasMessageContaining("Gemini request failed");
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.PROVIDER_BAD_REQUEST);
                    assertThat(ex.httpStatus()).isEqualTo(400);
                });
    }

    @Test
    void promptBlockReasonMapsToAiGenerationException() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "promptFeedback": {
                            "blockReason": "SAFETY"
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiGenerationException.class, ex -> {
                    assertThat(ex).hasMessage("Gemini blocked prompt: SAFETY");
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.PROVIDER_UNEXPECTED_RESPONSE);
                });
    }

    @Test
    void blankOutputTextMapsToAiGenerationException() {
        stubSuccess("  ", 10, 5, 15);

        assertThatThrownBy(() -> client.summarize(summarizationRequest("gemini-3.5-flash")))
                .isInstanceOfSatisfying(AiGenerationException.class, ex -> {
                    assertThat(ex).hasMessage("Gemini returned blank summary");
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.PROVIDER_UNEXPECTED_RESPONSE);
                });
    }

    @Test
    void missingUsageMetadataMapsToZeroTokenUsage() {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "candidates": [
                            {
                              "content": {
                                "parts": [
                                  {"text": "summary"}
                                ]
                              }
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        AiSummarizationResponse response = client.summarize(summarizationRequest("gemini-3.5-flash"));

        assertThat(response.tokenUsage().inputTokens()).isZero();
        assertThat(response.tokenUsage().outputTokens()).isZero();
        assertThat(response.tokenUsage().totalTokens()).isZero();
        assertThat(response.tokenUsage().source()).isEqualTo(AiTokenUsageSource.MISSING);
    }

    private void stubSuccess(String outputText, int promptTokens, int candidateTokens, int totalTokens) {
        server.expect(requestTo(GENERATE_CONTENT_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        successJson(outputText, promptTokens, candidateTokens, totalTokens),
                        MediaType.APPLICATION_JSON
                ));
    }

    private static String successJson(String outputText, int promptTokens, int candidateTokens, int totalTokens) {
        return """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "%s"
                          }
                        ]
                      },
                      "finishReason": "STOP"
                    }
                  ],
                  "usageMetadata": {
                    "promptTokenCount": %d,
                    "candidatesTokenCount": %d,
                    "totalTokenCount": %d
                  }
                }
                """.formatted(outputText, promptTokens, candidateTokens, totalTokens);
    }

    private static AiSummarizationRequest summarizationRequest(String model) {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                AiProvider.GOOGLE_GEMINI,
                model,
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

    private static AiProperties geminiEnabledProperties() {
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
                                false,
                                "",
                                URI.create("https://api.anthropic.com"),
                                Duration.ofSeconds(60),
                                "2023-06-01"
                        ),
                        new AiProperties.Gemini(
                                true,
                                "test-key",
                                URI.create("http://localhost:9999"),
                                Duration.ofSeconds(5)
                        )
                ),
                new AiProperties.ModeSelection(50_000, 150_000),
                List.of()
        );
    }
}
