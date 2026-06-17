package com.example.documentsummary.ai.summary;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.AiClientRouter;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.summary.model.GeneratedSummary;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.processing.deadline.ProcessingDeadline;
import com.example.documentsummary.processing.deadline.ProcessingTimeoutException;
import com.example.documentsummary.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultSummaryGenerationServiceTest {

    private final StubAiClient client = new StubAiClient();
    private final StubAiClientRouter router = new StubAiClientRouter(client);
    private final DefaultSummaryGenerationService service = new DefaultSummaryGenerationService(router);
    private AiProcessingPlan plan;

    @BeforeEach
    void setUp() {
        plan = plan(AiProvider.OPENAI);
    }

    @Test
    void singleChunkUsesSingleDocumentSummaryTask() {
        service.generateSummary(plan, List.of(chunk(0, "one chunk")), generousDeadline());

        assertThat(client.requests).hasSize(1);
        assertThat(client.requests.getFirst().taskType()).isEqualTo(AiTaskType.SINGLE_DOCUMENT_SUMMARY);
    }

    @Test
    void singleChunkReturnsOneAiCall() {
        GeneratedSummary summary = service.generateSummary(
                plan,
                List.of(chunk(0, "one chunk")),
                generousDeadline()
        );

        assertThat(summary.aiCallCount()).isEqualTo(1);
        assertThat(summary.summaryText()).isEqualTo("summary-0");
    }

    @Test
    void multiChunkUsesChunkSummaryForEachChunkThenFinalCombinedSummary() {
        service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        );

        assertThat(client.requests).hasSize(3);
        assertThat(client.requests.get(0).taskType()).isEqualTo(AiTaskType.CHUNK_SUMMARY);
        assertThat(client.requests.get(1).taskType()).isEqualTo(AiTaskType.CHUNK_SUMMARY);
        assertThat(client.requests.get(2).taskType()).isEqualTo(AiTaskType.FINAL_COMBINED_SUMMARY);
    }

    @Test
    void multiChunkReturnsChunksPlusOneAiCalls() {
        GeneratedSummary summary = service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two"), chunk(2, "chunk three")),
                generousDeadline()
        );

        assertThat(summary.aiCallCount()).isEqualTo(4);
        assertThat(summary.summaryText()).isEqualTo("final-summary");
    }

    @Test
    void throwsAiGenerationExceptionForEmptyChunks() {
        assertThatThrownBy(() -> service.generateSummary(plan, List.of(), generousDeadline()))
                .isInstanceOf(AiGenerationException.class)
                .hasMessage("Cannot generate summary without chunks");
    }

    @Test
    void usesClientForPlanProvider() {
        plan = plan(AiProvider.GOOGLE_GEMINI);
        service.generateSummary(plan, List.of(chunk(0, "chunk")), generousDeadline());

        assertThat(router.lastProvider).isEqualTo(AiProvider.GOOGLE_GEMINI);
    }

    @Test
    void checksDeadlineBeforeAndAfterCalls() {
        ProcessingDeadline deadline = ProcessingDeadline.fromNow(
                new ExpiringClock(TestClockConfig.FIXED_INSTANT, 2),
                Duration.ofMinutes(20)
        );

        assertThatThrownBy(() -> service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                deadline
        )).isInstanceOf(ProcessingTimeoutException.class);
    }

    @Test
    void propagatesAiClientUnavailableException() {
        router.unavailable = true;

        assertThatThrownBy(() -> service.generateSummary(plan, List.of(chunk(0, "chunk")), generousDeadline()))
                .isInstanceOf(AiClientUnavailableException.class);
    }

    @Test
    void propagatesAiClientRateLimitException() {
        client.rateLimited = true;

        assertThatThrownBy(() -> service.generateSummary(plan, List.of(chunk(0, "chunk")), generousDeadline()))
                .isInstanceOf(AiClientRateLimitException.class);
    }

    @Test
    void propagatesAiGenerationException() {
        client.blankChunkSummary = true;

        assertThatThrownBy(() -> service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        )).isInstanceOf(AiGenerationException.class)
                .hasMessage("AI returned blank chunk summary");
    }

    private static DocumentChunk chunk(int index, String text) {
        return new DocumentChunk(index, text, 10);
    }

    private static AiProcessingPlan plan(AiProvider provider) {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                provider,
                "model-1",
                120_000,
                2_000,
                12_000,
                300,
                1,
                true
        );
        return new AiProcessingPlan(
                AiSummaryMode.STANDARD,
                AiSelectionType.AUTO,
                profile,
                new ChunkingPlan(12_000, 300, 100, 120)
        );
    }

    private static ProcessingDeadline generousDeadline() {
        return ProcessingDeadline.fromNow(
                Clock.fixed(TestClockConfig.FIXED_INSTANT, ZoneOffset.UTC),
                Duration.ofMinutes(20)
        );
    }

    private static final class StubAiClient implements AiClient {
        private final List<AiSummarizationRequest> requests = new ArrayList<>();
        private boolean rateLimited;
        private boolean blankChunkSummary;

        @Override
        public boolean supports(AiProvider provider) {
            return provider != null;
        }

        @Override
        public AiSummarizationResponse summarize(AiSummarizationRequest request) {
            requests.add(request);
            if (rateLimited) {
                throw new AiClientRateLimitException("rate limited");
            }
            if (blankChunkSummary && request.taskType() == AiTaskType.CHUNK_SUMMARY) {
                throw new AiGenerationException("AI returned blank chunk summary");
            }
            String summaryText = switch (request.taskType()) {
                case SINGLE_DOCUMENT_SUMMARY -> "summary-0";
                case CHUNK_SUMMARY -> "chunk-summary-" + request.chunkIndex();
                case FINAL_COMBINED_SUMMARY -> "final-summary";
            };
            return new AiSummarizationResponse(summaryText, new AiTokenUsage(5, 5, 10));
        }
    }

    private static final class StubAiClientRouter implements AiClientRouter {
        private final AiClient client;
        private AiProvider lastProvider;
        private boolean unavailable;

        private StubAiClientRouter(AiClient client) {
            this.client = client;
        }

        @Override
        public AiClient clientFor(AiProvider provider) {
            lastProvider = provider;
            if (unavailable) {
                throw new AiClientUnavailableException("unavailable");
            }
            return client;
        }
    }

    private static final class ExpiringClock extends Clock {
        private final Instant start;
        private final int expireOnCall;
        private int calls = 0;

        private ExpiringClock(Instant start, int expireOnCall) {
            this.start = start;
            this.expireOnCall = expireOnCall;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            calls++;
            if (calls >= expireOnCall) {
                return start.plus(Duration.ofMinutes(20));
            }
            return start;
        }
    }
}
