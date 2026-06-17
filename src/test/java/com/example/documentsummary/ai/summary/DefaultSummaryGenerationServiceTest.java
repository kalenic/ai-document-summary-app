package com.example.documentsummary.ai.summary;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.AiClientRouter;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.ai.prompt.AiPromptFactory;
import com.example.documentsummary.ai.prompt.AiPromptRequest;
import com.example.documentsummary.ai.prompt.DefaultAiPromptFactory;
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
    private final RecordingAiPromptFactory promptFactory = new RecordingAiPromptFactory(new DefaultAiPromptFactory());
    private final DefaultSummaryGenerationService service = new DefaultSummaryGenerationService(router, promptFactory);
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

    @Test
    void singleChunkUsesPromptFactoryBeforeAiClient() {
        service.generateSummary(plan, List.of(chunk(0, "one chunk")), generousDeadline());

        assertThat(promptFactory.requests).hasSize(1);
        assertThat(client.requests).hasSize(1);
        assertThat(promptFactory.requests.getFirst().taskType()).isEqualTo(AiTaskType.SINGLE_DOCUMENT_SUMMARY);
        assertThat(promptFactory.requests.getFirst().sourceText()).isEqualTo("one chunk");
    }

    @Test
    void chunkSummariesUsePromptFactoryForEachChunk() {
        service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        );

        assertThat(promptFactory.requests).hasSize(3);
        assertThat(promptFactory.requests.get(0).taskType()).isEqualTo(AiTaskType.CHUNK_SUMMARY);
        assertThat(promptFactory.requests.get(0).sourceText()).isEqualTo("chunk one");
        assertThat(promptFactory.requests.get(0).chunkIndex()).isEqualTo(0);
        assertThat(promptFactory.requests.get(0).totalChunks()).isEqualTo(2);
        assertThat(promptFactory.requests.get(1).taskType()).isEqualTo(AiTaskType.CHUNK_SUMMARY);
        assertThat(promptFactory.requests.get(1).sourceText()).isEqualTo("chunk two");
        assertThat(promptFactory.requests.get(1).chunkIndex()).isEqualTo(1);
        assertThat(promptFactory.requests.get(1).totalChunks()).isEqualTo(2);
    }

    @Test
    void finalCombinedSummaryUsesPromptFactoryForCombinedChunkSummaries() {
        service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        );

        AiPromptRequest finalRequest = promptFactory.requests.get(2);
        assertThat(finalRequest.taskType()).isEqualTo(AiTaskType.FINAL_COMBINED_SUMMARY);
        assertThat(finalRequest.sourceText()).isEqualTo("chunk-summary-0\n\nchunk-summary-1");
    }

    @Test
    void aiClientReceivesPromptCreatedByFactory() {
        service.generateSummary(plan, List.of(chunk(0, "one chunk")), generousDeadline());

        AiPrompt expectedPrompt = promptFactory.createdPrompts.getFirst();
        assertThat(client.requests.getFirst().prompt()).isSameAs(expectedPrompt);
        assertThat(client.requests.getFirst().prompt().sourceText()).isEqualTo("one chunk");
    }

    @Test
    void singleChunkReturnsProviderTokenUsage() {
        client.nextUsage = AiTokenUsage.providerReported(10, 2, 12);

        GeneratedSummary summary = service.generateSummary(
                plan,
                List.of(chunk(0, "one chunk")),
                generousDeadline()
        );

        assertThat(summary.tokenUsage()).isEqualTo(AiTokenUsage.providerReported(10, 2, 12));
    }

    @Test
    void multiChunkAggregatesTokenUsageAcrossChunkAndFinalCalls() {
        client.usageByCall = List.of(
                AiTokenUsage.providerReported(10, 2, 12),
                AiTokenUsage.providerReported(20, 3, 23),
                AiTokenUsage.providerReported(30, 4, 34)
        );

        GeneratedSummary summary = service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        );

        assertThat(summary.tokenUsage()).isEqualTo(AiTokenUsage.providerReported(60, 9, 69));
    }

    @Test
    void multiChunkAggregatesMixedUsageSourceWhenAnyCallHasDifferentSource() {
        client.usageByCall = List.of(
                AiTokenUsage.providerReported(10, 2, 12),
                AiTokenUsage.missing(),
                AiTokenUsage.providerReported(30, 4, 34)
        );

        GeneratedSummary summary = service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        );

        assertThat(summary.tokenUsage().inputTokens()).isEqualTo(40);
        assertThat(summary.tokenUsage().outputTokens()).isEqualTo(6);
        assertThat(summary.tokenUsage().totalTokens()).isEqualTo(46);
        assertThat(summary.tokenUsage().source()).isEqualTo(AiTokenUsageSource.MIXED);
    }

    @Test
    void multiChunkReturnsMissingUsageWhenAllCallsHaveMissingUsage() {
        client.usageByCall = List.of(
                AiTokenUsage.missing(),
                AiTokenUsage.missing(),
                AiTokenUsage.missing()
        );

        GeneratedSummary summary = service.generateSummary(
                plan,
                List.of(chunk(0, "chunk one"), chunk(1, "chunk two")),
                generousDeadline()
        );

        assertThat(summary.tokenUsage()).isEqualTo(AiTokenUsage.missing());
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

    private static final class RecordingAiPromptFactory implements AiPromptFactory {
        private final AiPromptFactory delegate;
        private final List<AiPromptRequest> requests = new ArrayList<>();
        private final List<AiPrompt> createdPrompts = new ArrayList<>();

        private RecordingAiPromptFactory(AiPromptFactory delegate) {
            this.delegate = delegate;
        }

        @Override
        public AiPrompt createPrompt(AiPromptRequest request) {
            requests.add(request);
            AiPrompt prompt = delegate.createPrompt(request);
            createdPrompts.add(prompt);
            return prompt;
        }
    }

    private static final class StubAiClient implements AiClient {
        private final List<AiSummarizationRequest> requests = new ArrayList<>();
        private boolean rateLimited;
        private boolean blankChunkSummary;
        private AiTokenUsage nextUsage = AiTokenUsage.estimated(5, 5);
        private List<AiTokenUsage> usageByCall = List.of();
        private int callIndex;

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
            AiTokenUsage usage = resolveUsage();
            return new AiSummarizationResponse(summaryText, usage);
        }

        private AiTokenUsage resolveUsage() {
            if (!usageByCall.isEmpty()) {
                AiTokenUsage usage = usageByCall.get(Math.min(callIndex, usageByCall.size() - 1));
                callIndex++;
                return usage;
            }
            return nextUsage;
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
