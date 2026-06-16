package com.example.documentsummary.processing;

import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.chunking.DocumentChunker;
import com.example.documentsummary.chunking.exception.DocumentTooLargeForChunkingException;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.chunking.model.ChunkingResult;
import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.common.WorkerIdentityProvider;
import com.example.documentsummary.config.ChunkingProperties;
import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.extraction.DocumentExtractor;
import com.example.documentsummary.extraction.exception.CorruptedDocumentException;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.exception.PasswordProtectedDocumentException;
import com.example.documentsummary.extraction.exception.UnsupportedDocumentTypeException;
import com.example.documentsummary.extraction.model.DocumentExtractionInput;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.job.SummaryJobService;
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
    private static final String AI_NOT_IMPLEMENTED_MESSAGE = "AI summarization is not implemented yet.";
    private static final String DOCUMENT_TOO_LARGE_MESSAGE =
            "The document is too large to process with the current limits.";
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
    private final ChunkingProperties chunkingProperties;
    private final DocumentChunker documentChunker;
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
            ChunkingProperties chunkingProperties,
            DocumentChunker documentChunker,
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
        this.chunkingProperties = chunkingProperties;
        this.documentChunker = documentChunker;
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
                    null
            );
            return;
        }

        deadline.checkNotExpired();

        ChunkingPlan chunkingPlan = new ChunkingPlan(
                chunkingProperties.maxTokensPerChunk(),
                chunkingProperties.overlapTokens(),
                processingLimitProperties.maxChunks(),
                processingLimitProperties.maxAiCallsPerJob()
        );

        try {
            ChunkingResult chunkingResult = documentChunker.chunk(normalizedText.value(), chunkingPlan);

            deadline.checkNotExpired();

            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.AI_PROCESSING_FAILED,
                    AI_NOT_IMPLEMENTED_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    chunkingResult.chunks().size(),
                    chunkingResult.estimatedAiCallCount()
            );
        } catch (DocumentTooLargeForChunkingException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS,
                    DOCUMENT_TOO_LARGE_MESSAGE,
                    metrics,
                    processingTokenEstimate,
                    null,
                    null
            );
        }
    }

    private void markTerminalFailure(
            UUID jobId,
            SummaryJobErrorCode errorCode,
            String safeMessage,
            ContentMetrics metrics,
            TokenEstimate tokenEstimate,
            Integer chunkCount,
            Integer aiCallCount
    ) {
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
                null,
                null,
                null
        ));
    }

    private void deleteDurableFileBestEffort(ProcessingJobSnapshot job) {
        try {
            temporaryFileStorage.delete(job.storageBucket(), job.storageKey());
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
