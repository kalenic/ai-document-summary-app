package com.example.documentsummary.processing;

import com.example.documentsummary.ai.exception.AiClientException;
import com.example.documentsummary.ai.exception.AiClientRateLimitException;
import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.exception.AiProfileUnavailableException;
import com.example.documentsummary.ai.exception.AiProviderFailureReason;
import com.example.documentsummary.ai.exception.DocumentTooLargeForAiProfileException;
import com.example.documentsummary.ai.summary.SummaryGenerationService;
import com.example.documentsummary.ai.summary.model.GeneratedSummary;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiPlanningInput;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.plan.AiProcessingPlanFactory;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.chunking.DocumentChunker;
import com.example.documentsummary.chunking.exception.DocumentTooLargeForChunkingException;
import com.example.documentsummary.chunking.model.ChunkingResult;
import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.common.WorkerIdentityProvider;
import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.extraction.DocumentExtractor;
import com.example.documentsummary.extraction.exception.CorruptedDocumentException;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.exception.PasswordProtectedDocumentException;
import com.example.documentsummary.extraction.exception.UnsupportedDocumentTypeException;
import com.example.documentsummary.extraction.model.DocumentExtractionInput;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.command.CompleteSummaryCommand;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.view.ProcessingJobSnapshot;
import com.example.documentsummary.processing.deadline.ProcessingDeadline;
import com.example.documentsummary.processing.deadline.ProcessingTimeoutException;
import com.example.documentsummary.processing.limit.ProcessingLimitDecision;
import com.example.documentsummary.processing.limit.ProcessingLimitInput;
import com.example.documentsummary.processing.limit.ProcessingLimitPolicy;
import com.example.documentsummary.processing.token.TokenEstimator;
import com.example.documentsummary.storage.ProcessingInputFile;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.storage.exception.InputFileMissingException;
import com.example.documentsummary.storage.exception.TemporaryStorageUnavailableException;
import com.example.documentsummary.text.ContentMetricsCalculator;
import com.example.documentsummary.text.ExtractedTextNormalizer;
import com.example.documentsummary.text.MinimumContentDecision;
import com.example.documentsummary.text.MinimumContentPolicy;
import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.text.model.NormalizedText;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;

@Service
public class SummarizationJobProcessor {

    private static final Logger log = LoggerFactory.getLogger(SummarizationJobProcessor.class);
    private static final String DOCUMENT_TOO_LARGE_MESSAGE =
            "The document is too large to process with the current limits.";
    private static final String DOCUMENT_TOO_LARGE_FOR_PROFILE_MESSAGE =
            "The document is too large to process with the selected AI profile.";
    private static final String AI_PROFILE_UNAVAILABLE_MESSAGE =
            "No AI processing profile is available for the selected mode.";
    private static final String AI_CLIENT_UNAVAILABLE_MESSAGE =
            "No AI client is available for the selected provider.";
    private static final String AI_PROVIDER_UNAVAILABLE_MESSAGE =
            "The AI provider is temporarily unavailable.";
    private static final String AI_CLIENT_RATE_LIMITED_MESSAGE =
            "The AI provider is temporarily rate limited.";
    private static final String AI_SUMMARIZATION_FAILED_MESSAGE = "AI summarization failed.";
    private static final String AI_INVALID_PROVIDER_RESPONSE_MESSAGE =
            "The AI provider returned an invalid response.";
    private static final String PROCESSING_TIMEOUT_MESSAGE =
            "The job did not finish within the allowed processing time.";

    private final SummaryJobService summaryJobService;
    private final WorkerIdentityProvider workerIdentityProvider;
    private final SafeErrorMessageResolver safeErrorMessageResolver;
    private final TemporaryFileStorage temporaryFileStorage;
    private final DocumentExtractor documentExtractor;
    private final ExtractedTextNormalizer extractedTextNormalizer;
    private final ContentMetricsCalculator contentMetricsCalculator;
    private final MinimumContentPolicy minimumContentPolicy;
    private final TokenEstimator tokenEstimator;
    private final ProcessingLimitPolicy processingLimitPolicy;
    private final ProcessingLimitProperties processingLimitProperties;
    private final AiProcessingPlanFactory aiProcessingPlanFactory;
    private final DocumentChunker documentChunker;
    private final SummaryGenerationService summaryGenerationService;
    private final Clock clock;

    public SummarizationJobProcessor(
            SummaryJobService summaryJobService,
            WorkerIdentityProvider workerIdentityProvider,
            SafeErrorMessageResolver safeErrorMessageResolver,
            TemporaryFileStorage temporaryFileStorage,
            DocumentExtractor documentExtractor,
            ExtractedTextNormalizer extractedTextNormalizer,
            ContentMetricsCalculator contentMetricsCalculator,
            MinimumContentPolicy minimumContentPolicy,
            TokenEstimator tokenEstimator,
            ProcessingLimitPolicy processingLimitPolicy,
            ProcessingLimitProperties processingLimitProperties,
            AiProcessingPlanFactory aiProcessingPlanFactory,
            DocumentChunker documentChunker,
            SummaryGenerationService summaryGenerationService,
            Clock clock
    ) {
        this.summaryJobService = summaryJobService;
        this.workerIdentityProvider = workerIdentityProvider;
        this.safeErrorMessageResolver = safeErrorMessageResolver;
        this.temporaryFileStorage = temporaryFileStorage;
        this.documentExtractor = documentExtractor;
        this.extractedTextNormalizer = extractedTextNormalizer;
        this.contentMetricsCalculator = contentMetricsCalculator;
        this.minimumContentPolicy = minimumContentPolicy;
        this.tokenEstimator = tokenEstimator;
        this.processingLimitPolicy = processingLimitPolicy;
        this.processingLimitProperties = processingLimitProperties;
        this.aiProcessingPlanFactory = aiProcessingPlanFactory;
        this.documentChunker = documentChunker;
        this.summaryGenerationService = summaryGenerationService;
        this.clock = clock;
    }

    public void process(UUID jobId) {
        ClaimJobResult claimResult = summaryJobService.tryClaimForProcessing(
                jobId,
                workerIdentityProvider.workerId()
        );

        if (claimResult instanceof ClaimJobResult.NotClaimed notClaimed) {
            log.info("Job {} not claimed: {}", jobId, notClaimed.reason());
            return;
        }

        ProcessingJobSnapshot job = ((ClaimJobResult.Claimed) claimResult).job();
        ProcessingDeadline deadline = ProcessingDeadline.fromNow(
                clock,
                processingLimitProperties.maxProcessingDuration()
        );
        boolean terminal = false;

        try {
            deadline.checkNotExpired();

            try (ProcessingInputFile inputFile = temporaryFileStorage.prepareForProcessing(
                    job.storageBucket(),
                    job.storageKey()
            )) {
                deadline.checkNotExpired();

                ExtractedDocument extractedDocument = documentExtractor.extract(
                        inputFile,
                        new DocumentExtractionInput(
                                job.originalFilename(),
                                job.contentType(),
                                job.fileSizeBytes()
                        )
                );

                deadline.checkNotExpired();

                if (extractedDocument.ocrRequired()) {
                    markTerminalFailure(
                            jobId,
                            SummaryJobErrorCode.OCR_NOT_SUPPORTED,
                            safeErrorMessageResolver.resolve(SummaryJobErrorCode.OCR_NOT_SUPPORTED),
                            null,
                            null,
                            null,
                            null,
                            null
                    );
                    terminal = true;
                    return;
                }

                NormalizedText normalizedText = extractedTextNormalizer.normalize(extractedDocument.text());
                ContentMetrics metrics = contentMetricsCalculator.calculate(normalizedText);
                MinimumContentDecision decision = minimumContentPolicy.evaluate(metrics);

                deadline.checkNotExpired();

                switch (decision) {
                    case NO_EXTRACTABLE_TEXT -> {
                        summaryJobService.markCompletedWithNoExtractableText(jobId, metrics);
                        terminal = true;
                    }
                    case INSUFFICIENT_CONTENT -> {
                        summaryJobService.markCompletedWithInsufficientContent(jobId, metrics);
                        terminal = true;
                    }
                    case PROCESSABLE -> {
                        processProcessableDocument(
                                jobId,
                                deadline,
                                job,
                                normalizedText,
                                metrics,
                                extractedDocument
                        );
                        terminal = true;
                    }
                }
            }
        } catch (InputFileMissingException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.INPUT_FILE_MISSING,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.INPUT_FILE_MISSING),
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (UnsupportedDocumentTypeException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.UNSUPPORTED_FILE_TYPE,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.UNSUPPORTED_FILE_TYPE),
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (PasswordProtectedDocumentException | CorruptedDocumentException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.EXTRACTION_FAILED,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.EXTRACTION_FAILED),
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (DocumentExtractionException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.EXTRACTION_FAILED,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.EXTRACTION_FAILED),
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (TemporaryStorageUnavailableException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.STORAGE_ERROR,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.STORAGE_ERROR),
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (ProcessingTimeoutException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.PROCESSING_TIMEOUT,
                    PROCESSING_TIMEOUT_MESSAGE,
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (DocumentTooLargeForChunkingException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS,
                    DOCUMENT_TOO_LARGE_MESSAGE,
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } catch (Exception e) {
            log.error("Unexpected processing failure for job {}", jobId, e);
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.INTERNAL_ERROR,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.INTERNAL_ERROR),
                    null,
                    null,
                    null,
                    null,
                    null
            );
            terminal = true;
        } finally {
            if (terminal) {
                deleteDurableFileBestEffort(job);
            }
        }
    }

    private void processProcessableDocument(
            UUID jobId,
            ProcessingDeadline deadline,
            ProcessingJobSnapshot job,
            NormalizedText normalizedText,
            ContentMetrics metrics,
            ExtractedDocument extractedDocument
    ) {
        deadline.checkNotExpired();

        TokenEstimate processingTokenEstimate = tokenEstimator.estimate(normalizedText.value());

        ProcessingLimitDecision limitDecision = processingLimitPolicy.evaluate(
                new ProcessingLimitInput(
                        metrics,
                        processingTokenEstimate,
                        extractedDocument.metadata()
                )
        );

        if (limitDecision == ProcessingLimitDecision.TOO_LARGE) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS,
                    DOCUMENT_TOO_LARGE_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    null,
                    null,
                    null
            );
            return;
        }

        deadline.checkNotExpired();

        AiProcessingPlan aiProcessingPlan = null;
        ChunkingResult chunkingResult = null;
        try {
            aiProcessingPlan = aiProcessingPlanFactory.createPlan(
                    new AiPlanningInput(
                            job.requestedMode(),
                            job.selectionType(),
                            metrics,
                            processingTokenEstimate
                    )
            );
            chunkingResult = documentChunker.chunk(normalizedText.value(), aiProcessingPlan.chunkingPlan());

            deadline.checkNotExpired();

            GeneratedSummary generatedSummary = summaryGenerationService.generateSummary(
                    aiProcessingPlan,
                    chunkingResult.chunks(),
                    deadline
            );

            int estimatedOutputTokens = tokenEstimator.estimate(generatedSummary.summaryText()).estimatedInputTokens();

            summaryJobService.markCompletedWithSummary(jobId, new CompleteSummaryCommand(
                    generatedSummary.summaryText(),
                    aiProcessingPlan.selectedMode(),
                    aiProcessingPlan.profile().provider(),
                    aiProcessingPlan.profile().model(),
                    metrics,
                    processingTokenEstimate,
                    chunkingResult.chunks().size(),
                    generatedSummary.aiCallCount(),
                    estimatedOutputTokens,
                    generatedSummary.tokenUsage()
            ));
        } catch (DocumentTooLargeForAiProfileException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS,
                    DOCUMENT_TOO_LARGE_FOR_PROFILE_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    null,
                    null,
                    null
            );
        } catch (AiProfileUnavailableException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE,
                    AI_PROFILE_UNAVAILABLE_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    null,
                    null,
                    null
            );
        } catch (AiClientUnavailableException e) {
            SummaryJobErrorCode errorCode = SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE;
            logAiProviderFailure(jobId, aiProcessingPlan, e, errorCode);
            markTerminalFailure(
                    jobId,
                    errorCode,
                    publicMessageForUnavailable(e),
                    metrics,
                    processingTokenEstimate,
                    chunkCountOrNull(chunkingResult),
                    null,
                    aiProcessingPlan
            );
        } catch (AiClientRateLimitException e) {
            SummaryJobErrorCode errorCode = SummaryJobErrorCode.AI_PROVIDER_RATE_LIMITED;
            logAiProviderFailure(jobId, aiProcessingPlan, e, errorCode);
            markTerminalFailure(
                    jobId,
                    errorCode,
                    AI_CLIENT_RATE_LIMITED_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    chunkCountOrNull(chunkingResult),
                    null,
                    aiProcessingPlan
            );
        } catch (AiGenerationException e) {
            SummaryJobErrorCode errorCode = SummaryJobErrorCode.AI_PROCESSING_FAILED;
            logAiProviderFailure(jobId, aiProcessingPlan, e, errorCode);
            markTerminalFailure(
                    jobId,
                    errorCode,
                    publicMessageForGeneration(e),
                    metrics,
                    processingTokenEstimate,
                    chunkCountOrNull(chunkingResult),
                    null,
                    aiProcessingPlan
            );
        } catch (AiClientException e) {
            SummaryJobErrorCode errorCode = SummaryJobErrorCode.AI_PROCESSING_FAILED;
            logAiProviderFailure(jobId, aiProcessingPlan, e, errorCode);
            markTerminalFailure(
                    jobId,
                    errorCode,
                    AI_SUMMARIZATION_FAILED_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    chunkCountOrNull(chunkingResult),
                    null,
                    aiProcessingPlan
            );
        } catch (DocumentTooLargeForChunkingException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS,
                    DOCUMENT_TOO_LARGE_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    null,
                    null,
                    aiProcessingPlan
            );
        }
    }

    private static Integer chunkCountOrNull(ChunkingResult chunkingResult) {
        return chunkingResult == null ? null : chunkingResult.chunks().size();
    }

    private String publicMessageForUnavailable(AiClientUnavailableException exception) {
        if (exception.reason() == AiProviderFailureReason.CLIENT_NOT_CONFIGURED) {
            return AI_CLIENT_UNAVAILABLE_MESSAGE;
        }
        return AI_PROVIDER_UNAVAILABLE_MESSAGE;
    }

    private String publicMessageForGeneration(AiGenerationException exception) {
        if (exception.reason() == AiProviderFailureReason.PROVIDER_UNEXPECTED_RESPONSE) {
            return AI_INVALID_PROVIDER_RESPONSE_MESSAGE;
        }
        return AI_SUMMARIZATION_FAILED_MESSAGE;
    }

    private void logAiProviderFailure(
            UUID jobId,
            AiProcessingPlan aiProcessingPlan,
            AiClientException exception,
            SummaryJobErrorCode errorCode
    ) {
        AiProvider provider = exception.provider();
        String model = exception.model();

        if (provider == null && aiProcessingPlan != null) {
            provider = aiProcessingPlan.profile().provider();
        }
        if (model == null && aiProcessingPlan != null) {
            model = aiProcessingPlan.profile().model();
        }

        log.warn(
                "Summary job failed due to AI provider error: jobId={}, provider={}, model={}, reason={}, errorCode={}",
                jobId,
                provider,
                model,
                exception.reason(),
                errorCode
        );
    }

    private void markTerminalFailure(
            UUID jobId,
            SummaryJobErrorCode errorCode,
            String safeMessage,
            ContentMetrics metrics,
            TokenEstimate tokenEstimate,
            Integer chunkCount,
            Integer aiCallCount,
            AiProcessingPlan aiProcessingPlan
    ) {
        AiSummaryMode selectedMode = aiProcessingPlan == null ? null : aiProcessingPlan.selectedMode();
        AiProvider selectedProvider = aiProcessingPlan == null ? null : aiProcessingPlan.profile().provider();
        String selectedModel = aiProcessingPlan == null ? null : aiProcessingPlan.profile().model();

        TokenEstimate estimateToStore = tokenEstimate;

        if (estimateToStore == null && metrics != null) {
            estimateToStore = new TokenEstimate(metrics.estimatedTokens());
        }

        summaryJobService.markFailed(jobId, new FailJobCommand(
                errorCode,
                safeMessage,
                metrics,
                estimateToStore,
                chunkCount,
                aiCallCount,
                selectedMode,
                selectedProvider,
                selectedModel
        ));
    }

    private void deleteDurableFileBestEffort(ProcessingJobSnapshot job) {
        try {
            temporaryFileStorage.delete(job.storageBucket(), job.storageKey());
            summaryJobService.markStorageDeleted(job.jobId());
        } catch (Exception e) {
            log.warn(
                    "Failed to delete durable temporary file for job {} at {}/{}",
                    job.jobId(),
                    job.storageBucket(),
                    job.storageKey(),
                    e
            );
        }
    }
}
