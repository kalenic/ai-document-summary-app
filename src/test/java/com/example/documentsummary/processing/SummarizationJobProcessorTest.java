package com.example.documentsummary.processing;

import com.example.documentsummary.ai.exception.AiClientException;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.exception.AiProfileUnavailableException;
import com.example.documentsummary.ai.exception.AiProviderFailureReason;
import com.example.documentsummary.ai.exception.DocumentTooLargeForAiProfileException;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;
import com.example.documentsummary.ai.summary.SummaryGenerationService;
import com.example.documentsummary.ai.summary.model.GeneratedSummary;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiPlanningInput;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.plan.AiProcessingPlanFactory;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.chunking.DocumentChunker;
import com.example.documentsummary.chunking.exception.DocumentTooLargeForChunkingException;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.chunking.model.ChunkingResult;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.common.WorkerIdentityProvider;
import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.extraction.DocumentExtractor;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.model.DocumentExtractionInput;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.command.CompleteSummaryCommand;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.result.ClaimRejectionReason;
import com.example.documentsummary.job.view.ProcessingJobSnapshot;
import com.example.documentsummary.processing.limit.ProcessingLimitDecision;
import com.example.documentsummary.processing.limit.ProcessingLimitInput;
import com.example.documentsummary.processing.limit.ProcessingLimitPolicy;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.processing.token.TokenEstimator;
import com.example.documentsummary.storage.ProcessingInputFile;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.storage.exception.InputFileMissingException;
import com.example.documentsummary.support.TestClockConfig;
import com.example.documentsummary.text.ContentMetricsCalculator;
import com.example.documentsummary.text.ExtractedTextNormalizer;
import com.example.documentsummary.text.MinimumContentDecision;
import com.example.documentsummary.text.MinimumContentPolicy;
import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.text.model.NormalizedText;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SummarizationJobProcessorTest {

    @Mock
    private SummaryJobService summaryJobService;

    @Mock
    private WorkerIdentityProvider workerIdentityProvider;

    @Mock
    private SafeErrorMessageResolver safeErrorMessageResolver;

    @Mock
    private TemporaryFileStorage temporaryFileStorage;

    @Mock
    private DocumentExtractor documentExtractor;

    @Mock
    private ExtractedTextNormalizer extractedTextNormalizer;

    @Mock
    private ContentMetricsCalculator contentMetricsCalculator;

    @Mock
    private MinimumContentPolicy minimumContentPolicy;

    @Mock
    private TokenEstimator tokenEstimator;

    @Mock
    private ProcessingLimitPolicy processingLimitPolicy;

    @Mock
    private AiProcessingPlanFactory aiProcessingPlanFactory;

    @Mock
    private DocumentChunker documentChunker;

    @Mock
    private SummaryGenerationService summaryGenerationService;

    @TempDir
    Path tempDir;

    private final ProcessingLimitProperties processingLimitProperties = new ProcessingLimitProperties(
            52_428_800L,
            500,
            1_000_000,
            250_000,
            100,
            120,
            Duration.ofMinutes(20)
    );

    private SummarizationJobProcessor processor;
    private UUID jobId;
    private ProcessingJobSnapshot jobSnapshot;

    @BeforeEach
    void setUp() {
        processor = new SummarizationJobProcessor(
                summaryJobService,
                workerIdentityProvider,
                safeErrorMessageResolver,
                temporaryFileStorage,
                documentExtractor,
                extractedTextNormalizer,
                contentMetricsCalculator,
                minimumContentPolicy,
                tokenEstimator,
                processingLimitPolicy,
                processingLimitProperties,
                aiProcessingPlanFactory,
                documentChunker,
                summaryGenerationService,
                Clock.fixed(TestClockConfig.FIXED_INSTANT, ZoneOffset.UTC)
        );

        jobId = UUID.randomUUID();
        jobSnapshot = new ProcessingJobSnapshot(
                jobId,
                "doc.txt",
                "local",
                "summary-jobs/" + jobId + "/input",
                "text/plain",
                100L,
                AiSelectionType.AUTO,
                null
        );

        when(workerIdentityProvider.workerId()).thenReturn("worker-1");
        when(summaryJobService.tryClaimForProcessing(jobId, "worker-1"))
                .thenReturn(new ClaimJobResult.Claimed(jobSnapshot));
        when(safeErrorMessageResolver.resolve(any())).thenAnswer(invocation -> invocation.getArgument(0).toString());
    }

    @Test
    void notClaimedReturnsWithoutProcessing() {
        when(summaryJobService.tryClaimForProcessing(jobId, "worker-1"))
                .thenReturn(new ClaimJobResult.NotClaimed(ClaimRejectionReason.NOT_PENDING));

        processor.process(jobId);

        verify(temporaryFileStorage, never()).prepareForProcessing(any(), any());
        verify(documentExtractor, never()).extract(any(), any());
    }

    @Test
    void ocrRequiredMarksFailedWithOcrNotSupported() throws Exception {
        stubExtraction(new ExtractedDocument(
                "",
                true,
                new DocumentExtractionMetadata("text/plain", null, 0)
        ));

        processor.process(jobId);

        verifyFailure(SummaryJobErrorCode.OCR_NOT_SUPPORTED);
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
    }

    @Test
    void noExtractableTextMarksCompleted() throws Exception {
        stubExtraction(new ExtractedDocument(
                "!!!",
                false,
                new DocumentExtractionMetadata("text/plain", null, 3)
        ));
        ContentMetrics metrics = new ContentMetrics(3, 0, 0, 0);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.NO_EXTRACTABLE_TEXT);

        processor.process(jobId);

        verify(summaryJobService).markCompletedWithNoExtractableText(jobId, metrics);
        verify(tokenEstimator, never()).estimate(any());
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
        verify(summaryJobService).markStorageDeleted(jobId);
    }

    @Test
    void insufficientContentMarksCompleted() throws Exception {
        stubExtraction(new ExtractedDocument(
                "short text",
                false,
                new DocumentExtractionMetadata("text/plain", null, 10)
        ));
        ContentMetrics metrics = new ContentMetrics(10, 25, 2, 3);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.INSUFFICIENT_CONTENT);

        processor.process(jobId);

        verify(summaryJobService).markCompletedWithInsufficientContent(jobId, metrics);
        verify(tokenEstimator, never()).estimate(any());
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
        verify(summaryJobService).markStorageDeleted(jobId);
    }

    @Test
    void processableRunsLimitCheckChunkingAndSummaryGenerationBeforeCompletion() throws Exception {
        ExtractedDocument extractedDocument = new ExtractedDocument(
                "This is enough text to be processable in a later phase.",
                false,
                new DocumentExtractionMetadata("text/plain", null, 55)
        );
        stubExtraction(extractedDocument);
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        TokenEstimate tokenEstimate = new TokenEstimate(100);
        AiProcessingPlan plan = defaultPlan(12_000, 300);
        ChunkingResult chunkingResult = new ChunkingResult(
                List.of(new DocumentChunk(0, "chunk-one", 100)),
                1
        );
        GeneratedSummary generatedSummary = generatedSummary("generated summary", 1, AiTokenUsage.providerReported(11, 22, 33));

        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(tokenEstimate);
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class)))
                .thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(plan);
        when(documentChunker.chunk(any(), any(ChunkingPlan.class))).thenReturn(chunkingResult);
        when(summaryGenerationService.generateSummary(eq(plan), eq(chunkingResult.chunks()), any()))
                .thenReturn(generatedSummary);

        processor.process(jobId);

        verify(tokenEstimator).estimate(extractedDocument.text());
        verify(processingLimitPolicy).evaluate(any(ProcessingLimitInput.class));
        verify(aiProcessingPlanFactory).createPlan(any(AiPlanningInput.class));
        verify(documentChunker).chunk(eq(extractedDocument.text()), any(ChunkingPlan.class));
        verify(summaryGenerationService).generateSummary(eq(plan), eq(chunkingResult.chunks()), any());

        ArgumentCaptor<CompleteSummaryCommand> commandCaptor = ArgumentCaptor.forClass(CompleteSummaryCommand.class);
        verify(summaryJobService).markCompletedWithSummary(eq(jobId), commandCaptor.capture());
        CompleteSummaryCommand command = commandCaptor.getValue();
        assertThat(command.summaryText()).isEqualTo("generated summary");
        assertThat(command.contentMetrics()).isEqualTo(metrics);
        assertThat(command.tokenEstimate().estimatedInputTokens()).isEqualTo(100);
        assertThat(command.chunkCount()).isEqualTo(1);
        assertThat(command.aiCallCount()).isEqualTo(1);
        assertThat(command.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
        assertThat(command.selectedProvider()).isEqualTo(AiProvider.OPENAI);
        assertThat(command.selectedModel()).isEqualTo("test-model");
        assertThat(command.aiTokenUsage().inputTokens()).isEqualTo(11);
        assertThat(command.aiTokenUsage().outputTokens()).isEqualTo(22);
        assertThat(command.aiTokenUsage().totalTokens()).isEqualTo(33);
        assertThat(command.aiTokenUsage().source()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
        assertThat(command.estimatedOutputTokens()).isEqualTo(100);
        assertThat(command.tokenEstimate().estimatedInputTokens()).isEqualTo(100);
        verify(summaryJobService, never()).markFailed(eq(jobId), any());
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
        verify(summaryJobService).markStorageDeleted(jobId);
    }

    @Test
    void successfulSummaryDeletesStorageAndMarksStorageDeleted() throws Exception {
        stubProcessableInputs();
        stubProcessablePipeline(
                defaultPlan(777, 22),
                new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 2),
                generatedSummary("generated summary", 2, AiTokenUsage.estimated(1, 1))
        );

        processor.process(jobId);

        var inOrder = inOrder(temporaryFileStorage, summaryJobService);
        inOrder.verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
        inOrder.verify(summaryJobService).markStorageDeleted(jobId);
    }

    @Test
    void storageDeleteFailureDoesNotMarkStorageDeleted() throws Exception {
        stubProcessableInputs();
        stubProcessablePipeline(
                defaultPlan(777, 22),
                new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 2),
                generatedSummary("generated summary", 2, AiTokenUsage.estimated(1, 1))
        );
        doThrow(new RuntimeException("delete failed"))
                .when(temporaryFileStorage).delete("local", jobSnapshot.storageKey());

        processor.process(jobId);

        verify(summaryJobService).markCompletedWithSummary(eq(jobId), any(CompleteSummaryCommand.class));
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
        verify(summaryJobService, never()).markStorageDeleted(jobId);
    }

    @Test
    void processableContentUsesAiProcessingPlanFactory() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        TokenEstimate tokenEstimate = new TokenEstimate(100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(tokenEstimate);
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(12_000, 300));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenReturn(generatedSummary("generated summary", 1, AiTokenUsage.estimated(1, 1)));

        processor.process(jobId);

        ArgumentCaptor<AiPlanningInput> inputCaptor = ArgumentCaptor.forClass(AiPlanningInput.class);
        verify(aiProcessingPlanFactory).createPlan(inputCaptor.capture());
        AiPlanningInput input = inputCaptor.getValue();
        assertThat(input.requestedMode()).isEqualTo(jobSnapshot.requestedMode());
        assertThat(input.selectionType()).isEqualTo(jobSnapshot.selectionType());
        assertThat(input.contentMetrics()).isEqualTo(metrics);
        assertThat(input.tokenEstimate()).isEqualTo(tokenEstimate);
    }

    @Test
    void processableContentUsesPlanChunkingPlan() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(777, 22));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenReturn(generatedSummary("generated summary", 1, AiTokenUsage.estimated(1, 1)));

        processor.process(jobId);

        ArgumentCaptor<ChunkingPlan> planCaptor = ArgumentCaptor.forClass(ChunkingPlan.class);
        verify(documentChunker).chunk(eq("processable text"), planCaptor.capture());
        assertThat(planCaptor.getValue().maxTokensPerChunk()).isEqualTo(777);
        assertThat(planCaptor.getValue().overlapTokens()).isEqualTo(22);
    }

    @Test
    void processableContentGeneratesSummaryAndCompletesJob() throws Exception {
        stubProcessableInputs();
        AiProcessingPlan plan = defaultPlan(777, 22);
        ChunkingResult chunkingResult = new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 2);
        stubProcessablePipeline(plan, chunkingResult, generatedSummary("generated summary", 2, AiTokenUsage.estimated(1, 1)));

        processor.process(jobId);

        verify(summaryGenerationService).generateSummary(eq(plan), eq(chunkingResult.chunks()), any());
        verify(summaryJobService).markCompletedWithSummary(eq(jobId), any(CompleteSummaryCommand.class));
        verify(summaryJobService, never()).markFailed(eq(jobId), any());
    }

    @Test
    void processableContentCompletionPersistsSelectedAiFields() throws Exception {
        stubProcessableInputs();
        AiProcessingPlan plan = defaultPlan(777, 22);
        stubProcessablePipeline(
                plan,
                new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 2),
                generatedSummary("generated summary", 2, AiTokenUsage.estimated(1, 1))
        );

        processor.process(jobId);

        ArgumentCaptor<CompleteSummaryCommand> commandCaptor = ArgumentCaptor.forClass(CompleteSummaryCommand.class);
        verify(summaryJobService).markCompletedWithSummary(eq(jobId), commandCaptor.capture());
        CompleteSummaryCommand command = commandCaptor.getValue();
        assertThat(command.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
        assertThat(command.selectedProvider()).isEqualTo(AiProvider.OPENAI);
        assertThat(command.selectedModel()).isEqualTo("test-model");
    }

    @Test
    void processableContentCompletionStoresChunkAndAiCallCounts() throws Exception {
        stubProcessableInputs();
        stubProcessablePipeline(
                defaultPlan(777, 22),
                new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10), new DocumentChunk(1, "chunk-two", 10)), 2),
                generatedSummary("generated summary", 3, AiTokenUsage.estimated(1, 1))
        );

        processor.process(jobId);

        ArgumentCaptor<CompleteSummaryCommand> commandCaptor = ArgumentCaptor.forClass(CompleteSummaryCommand.class);
        verify(summaryJobService).markCompletedWithSummary(eq(jobId), commandCaptor.capture());
        CompleteSummaryCommand command = commandCaptor.getValue();
        assertThat(command.chunkCount()).isEqualTo(2);
        assertThat(command.aiCallCount()).isEqualTo(3);
    }

    @Test
    void aiProviderUnavailableMarksFailedWithSafeMessage() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        AiProcessingPlan plan = defaultPlan(12_000, 300);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(plan);
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenThrow(new AiClientUnavailableException(
                        "Gemini request failed",
                        AiProvider.GOOGLE_GEMINI,
                        "gemini-3.1-flash-lite",
                        503,
                        AiProviderFailureReason.PROVIDER_UNAVAILABLE
                ));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE);
        assertThat(command.safeErrorMessage()).isEqualTo("The AI provider is temporarily unavailable.");
        assertThat(command.selectedProvider()).isEqualTo(AiProvider.OPENAI);
    }

    @Test
    void aiClientNotConfiguredMarksFailedWithNoClientMessage() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(12_000, 300));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenThrow(new AiClientUnavailableException(
                        "No AI client available for provider GOOGLE_GEMINI",
                        AiProvider.GOOGLE_GEMINI,
                        null,
                        null,
                        AiProviderFailureReason.CLIENT_NOT_CONFIGURED
                ));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE);
        assertThat(command.safeErrorMessage())
                .isEqualTo("No AI client is available for the selected provider.");
    }

    @Test
    void aiClientUnavailableMarksFailed() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        AiProcessingPlan plan = defaultPlan(12_000, 300);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(plan);
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenThrow(new AiClientUnavailableException(
                        "unavailable",
                        AiProvider.OPENAI,
                        "test-model",
                        503,
                        AiProviderFailureReason.PROVIDER_UNAVAILABLE
                ));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE);
        assertThat(command.safeErrorMessage()).isEqualTo("The AI provider is temporarily unavailable.");
        assertThat(command.contentMetrics()).isEqualTo(metrics);
        assertThat(command.tokenEstimate().estimatedInputTokens()).isEqualTo(100);
        assertThat(command.chunkCount()).isEqualTo(1);
        assertThat(command.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
        assertThat(command.selectedProvider()).isEqualTo(AiProvider.OPENAI);
        assertThat(command.selectedModel()).isEqualTo("test-model");
    }

    @Test
    void aiClientRateLimitedMarksFailed() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(12_000, 300));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenThrow(new AiClientRateLimitException("rate limited"));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROVIDER_RATE_LIMITED);
        assertThat(command.contentMetrics()).isEqualTo(metrics);
        assertThat(command.selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void aiGenerationFailureMarksFailed() throws Exception {
        stubProcessableInputs();
        when(contentMetricsCalculator.calculate(any())).thenReturn(new ContentMetrics(55, 400, 60, 100));
        when(minimumContentPolicy.evaluate(any())).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(12_000, 300));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenThrow(new AiGenerationException(
                        "Gemini returned blank summary",
                        AiProvider.GOOGLE_GEMINI,
                        "gemini-3.1-flash-lite",
                        null,
                        AiProviderFailureReason.PROVIDER_UNEXPECTED_RESPONSE
                ));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROCESSING_FAILED);
        assertThat(commandCaptor.getValue().safeErrorMessage())
                .isEqualTo("The AI provider returned an invalid response.");
        assertThat(commandCaptor.getValue().selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void aiClientGenericFailureMarksFailed() throws Exception {
        stubProcessableInputs();
        when(contentMetricsCalculator.calculate(any())).thenReturn(new ContentMetrics(55, 400, 60, 100));
        when(minimumContentPolicy.evaluate(any())).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(12_000, 300));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenReturn(new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 1));
        when(summaryGenerationService.generateSummary(any(), any(), any()))
                .thenThrow(new AiClientException("client failed"));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROCESSING_FAILED);
        assertThat(commandCaptor.getValue().selectedProvider()).isEqualTo(AiProvider.OPENAI);
    }

    @Test
    void aiProfileUnavailableMarksFailedWithAiProviderUnavailable() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class)))
                .thenThrow(new AiProfileUnavailableException("none"));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE);
        assertThat(command.contentMetrics()).isEqualTo(metrics);
        assertThat(command.tokenEstimate().estimatedInputTokens()).isEqualTo(100);
        verify(documentChunker, never()).chunk(any(), any());
    }

    @Test
    void documentTooLargeForAiProfileMarksFailed() throws Exception {
        stubProcessableInputs();
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class)))
                .thenThrow(new DocumentTooLargeForAiProfileException("too large"));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS);
        assertThat(command.contentMetrics()).isEqualTo(metrics);
        assertThat(command.tokenEstimate().estimatedInputTokens()).isEqualTo(100);
        verify(documentChunker, never()).chunk(any(), any());
    }

    @Test
    void processingLimitTooLargeMarksFailedWithoutChunking() throws Exception {
        stubExtraction(new ExtractedDocument(
                "Processable text with enough content for the pipeline.",
                false,
                new DocumentExtractionMetadata("text/plain", null, 55)
        ));
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class)))
                .thenReturn(ProcessingLimitDecision.TOO_LARGE);

        processor.process(jobId);

        verify(documentChunker, never()).chunk(any(), any());
        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS);
        assertThat(commandCaptor.getValue().safeErrorMessage())
                .isEqualTo("The document is too large to process with the current limits.");
        assertThat(commandCaptor.getValue().contentMetrics()).isEqualTo(metrics);
        assertThat(commandCaptor.getValue().tokenEstimate().estimatedInputTokens()).isEqualTo(100);
    }

    @Test
    void documentTooLargeForChunkingMarksFailed() throws Exception {
        stubExtraction(new ExtractedDocument(
                "Processable text with enough content for the pipeline.",
                false,
                new DocumentExtractionMetadata("text/plain", null, 55)
        ));
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class)))
                .thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(defaultPlan(12_000, 300));
        when(documentChunker.chunk(any(), any(ChunkingPlan.class)))
                .thenThrow(new DocumentTooLargeForChunkingException("too many chunks"));

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS);
        assertThat(commandCaptor.getValue().contentMetrics()).isEqualTo(metrics);
        assertThat(commandCaptor.getValue().tokenEstimate().estimatedInputTokens()).isEqualTo(100);
        assertThat(commandCaptor.getValue().chunkCount()).isNull();
        assertThat(commandCaptor.getValue().aiCallCount()).isNull();
        assertThat(commandCaptor.getValue().selectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
        assertThat(commandCaptor.getValue().selectedProvider()).isEqualTo(AiProvider.OPENAI);
        assertThat(commandCaptor.getValue().selectedModel()).isEqualTo("test-model");
    }

    @Test
    void processingTimeoutMarksFailed() throws Exception {
        SummarizationJobProcessor timeoutProcessor = new SummarizationJobProcessor(
                summaryJobService,
                workerIdentityProvider,
                safeErrorMessageResolver,
                temporaryFileStorage,
                documentExtractor,
                extractedTextNormalizer,
                contentMetricsCalculator,
                minimumContentPolicy,
                tokenEstimator,
                processingLimitPolicy,
                processingLimitProperties,
                aiProcessingPlanFactory,
                documentChunker,
                summaryGenerationService,
                new ExpiringClock(TestClockConfig.FIXED_INSTANT, 2)
        );

        stubInputFile();

        timeoutProcessor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(SummaryJobErrorCode.PROCESSING_TIMEOUT);
        assertThat(commandCaptor.getValue().safeErrorMessage())
                .isEqualTo("The job did not finish within the allowed processing time.");
    }

    @Test
    void inputFileMissingMarksFailed() {
        when(temporaryFileStorage.prepareForProcessing("local", jobSnapshot.storageKey()))
                .thenThrow(new InputFileMissingException("missing"));

        processor.process(jobId);

        verifyFailure(SummaryJobErrorCode.INPUT_FILE_MISSING);
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
    }

    @Test
    void documentExtractionExceptionMarksFailedWithExtractionFailed() throws Exception {
        stubInputFile();
        when(documentExtractor.extract(any(), any(DocumentExtractionInput.class)))
                .thenThrow(new DocumentExtractionException("failed"));

        processor.process(jobId);

        verifyFailure(SummaryJobErrorCode.EXTRACTION_FAILED);
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
    }

    private void stubExtraction(ExtractedDocument extractedDocument) throws Exception {
        stubInputFile();
        when(documentExtractor.extract(any(), any(DocumentExtractionInput.class)))
                .thenReturn(extractedDocument);
        when(extractedTextNormalizer.normalize(extractedDocument.text()))
                .thenReturn(new NormalizedText(extractedDocument.text()));
    }

    private void stubInputFile() throws Exception {
        Path workingFile = tempDir.resolve("input.txt");
        Files.writeString(workingFile, "content");
        when(temporaryFileStorage.prepareForProcessing("local", jobSnapshot.storageKey()))
                .thenReturn(new ProcessingInputFile(workingFile, "local", jobSnapshot.storageKey()));
    }

    private void stubProcessableInputs() throws Exception {
        stubExtraction(new ExtractedDocument(
                "processable text",
                false,
                new DocumentExtractionMetadata("text/plain", null, 55)
        ));
    }

    private void stubProcessablePipeline(
            AiProcessingPlan plan,
            ChunkingResult chunkingResult,
            GeneratedSummary generatedSummary
    ) throws Exception {
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);
        when(tokenEstimator.estimate(any())).thenReturn(new TokenEstimate(100));
        when(processingLimitPolicy.evaluate(any(ProcessingLimitInput.class))).thenReturn(ProcessingLimitDecision.ALLOWED);
        when(aiProcessingPlanFactory.createPlan(any(AiPlanningInput.class))).thenReturn(plan);
        when(documentChunker.chunk(any(), any(ChunkingPlan.class))).thenReturn(chunkingResult);
        when(summaryGenerationService.generateSummary(eq(plan), eq(chunkingResult.chunks()), any()))
                .thenReturn(generatedSummary);
    }

    @Test
    void processableDocumentCompletesJobWithAggregatedAiTokenUsage() throws Exception {
        stubProcessableInputs();
        AiTokenUsage aggregatedUsage = AiTokenUsage.mixed(60, 9, 69);
        stubProcessablePipeline(
                defaultPlan(777, 22),
                new ChunkingResult(List.of(new DocumentChunk(0, "chunk", 10)), 2),
                generatedSummary("generated summary", 3, aggregatedUsage)
        );

        processor.process(jobId);

        ArgumentCaptor<CompleteSummaryCommand> commandCaptor = ArgumentCaptor.forClass(CompleteSummaryCommand.class);
        verify(summaryJobService).markCompletedWithSummary(eq(jobId), commandCaptor.capture());
        CompleteSummaryCommand command = commandCaptor.getValue();
        assertThat(command.aiTokenUsage()).isEqualTo(aggregatedUsage);
        assertThat(command.estimatedOutputTokens()).isEqualTo(100);
        assertThat(command.tokenEstimate().estimatedInputTokens()).isEqualTo(100);
    }

    private static GeneratedSummary generatedSummary(String summaryText, int aiCallCount, AiTokenUsage tokenUsage) {
        return new GeneratedSummary(summaryText, aiCallCount, tokenUsage);
    }

    private AiProcessingPlan defaultPlan(int maxTokensPerChunk, int overlapTokens) {
        AiProfile profile = new AiProfile(
                "test-profile",
                AiSummaryMode.DEEP_ANALYSIS,
                AiProvider.OPENAI,
                "test-model",
                200_000,
                4_000,
                maxTokensPerChunk,
                overlapTokens,
                1,
                true
        );
        ChunkingPlan chunkingPlan = new ChunkingPlan(
                maxTokensPerChunk,
                overlapTokens,
                processingLimitProperties.maxChunks(),
                processingLimitProperties.maxAiCallsPerJob()
        );
        return new AiProcessingPlan(AiSummaryMode.DEEP_ANALYSIS, jobSnapshot.selectionType(), profile, chunkingPlan);
    }

    private void verifyFailure(SummaryJobErrorCode errorCode) {
        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(errorCode);
        verify(summaryJobService).markStorageDeleted(jobId);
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
