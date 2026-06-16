package com.example.documentsummary.processing;

import com.example.documentsummary.ai.model.TokenEstimate;
import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.common.WorkerIdentityProvider;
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

import java.util.UUID;

@Service
public class SummarizationJobProcessor {

    private static final Logger log = LoggerFactory.getLogger(SummarizationJobProcessor.class);
    private static final String AI_NOT_IMPLEMENTED_MESSAGE = "AI summarization is not implemented yet.";

    private final SummaryJobService summaryJobService;
    private final WorkerIdentityProvider workerIdentityProvider;
    private final SafeErrorMessageResolver safeErrorMessageResolver;
    private final TemporaryFileStorage temporaryFileStorage;
    private final DocumentExtractor documentExtractor;
    private final ExtractedTextNormalizer extractedTextNormalizer;
    private final ContentMetricsCalculator contentMetricsCalculator;
    private final MinimumContentPolicy minimumContentPolicy;

    public SummarizationJobProcessor(
            SummaryJobService summaryJobService,
            WorkerIdentityProvider workerIdentityProvider,
            SafeErrorMessageResolver safeErrorMessageResolver,
            TemporaryFileStorage temporaryFileStorage,
            DocumentExtractor documentExtractor,
            ExtractedTextNormalizer extractedTextNormalizer,
            ContentMetricsCalculator contentMetricsCalculator,
            MinimumContentPolicy minimumContentPolicy
    ) {
        this.summaryJobService = summaryJobService;
        this.workerIdentityProvider = workerIdentityProvider;
        this.safeErrorMessageResolver = safeErrorMessageResolver;
        this.temporaryFileStorage = temporaryFileStorage;
        this.documentExtractor = documentExtractor;
        this.extractedTextNormalizer = extractedTextNormalizer;
        this.contentMetricsCalculator = contentMetricsCalculator;
        this.minimumContentPolicy = minimumContentPolicy;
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
        boolean terminal = false;

        try {
            try (ProcessingInputFile inputFile = temporaryFileStorage.prepareForProcessing(
                    job.storageBucket(),
                    job.storageKey()
            )) {
                ExtractedDocument extractedDocument = documentExtractor.extract(
                        inputFile,
                        new DocumentExtractionInput(
                                job.originalFilename(),
                                job.contentType(),
                                job.fileSizeBytes()
                        )
                );

                if (extractedDocument.ocrRequired()) {
                    markTerminalFailure(
                            jobId,
                            SummaryJobErrorCode.OCR_NOT_SUPPORTED,
                            safeErrorMessageResolver.resolve(SummaryJobErrorCode.OCR_NOT_SUPPORTED),
                            null
                    );
                    terminal = true;
                    return;
                }

                NormalizedText normalizedText = extractedTextNormalizer.normalize(extractedDocument.text());
                ContentMetrics metrics = contentMetricsCalculator.calculate(normalizedText);
                MinimumContentDecision decision = minimumContentPolicy.evaluate(metrics);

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
                        markTerminalFailure(
                                jobId,
                                SummaryJobErrorCode.AI_PROCESSING_FAILED,
                                AI_NOT_IMPLEMENTED_MESSAGE,
                                metrics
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
                    null
            );
            terminal = true;
        } catch (UnsupportedDocumentTypeException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.UNSUPPORTED_FILE_TYPE,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.UNSUPPORTED_FILE_TYPE),
                    null
            );
            terminal = true;
        } catch (PasswordProtectedDocumentException | CorruptedDocumentException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.EXTRACTION_FAILED,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.EXTRACTION_FAILED),
                    null
            );
            terminal = true;
        } catch (DocumentExtractionException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.EXTRACTION_FAILED,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.EXTRACTION_FAILED),
                    null
            );
            terminal = true;
        } catch (TemporaryStorageUnavailableException e) {
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.STORAGE_ERROR,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.STORAGE_ERROR),
                    null
            );
            terminal = true;
        } catch (Exception e) {
            log.error("Unexpected processing failure for job {}", jobId, e);
            markTerminalFailure(
                    jobId,
                    SummaryJobErrorCode.INTERNAL_ERROR,
                    safeErrorMessageResolver.resolve(SummaryJobErrorCode.INTERNAL_ERROR),
                    null
            );
            terminal = true;
        } finally {
            if (terminal) {
                deleteDurableFileBestEffort(job);
            }
        }
    }

    private void markTerminalFailure(
            UUID jobId,
            SummaryJobErrorCode errorCode,
            String safeMessage,
            ContentMetrics metrics
    ) {
        TokenEstimate tokenEstimate = metrics != null
                ? new TokenEstimate(metrics.estimatedTokens())
                : null;

        summaryJobService.markFailed(jobId, new FailJobCommand(
                errorCode,
                safeMessage,
                metrics,
                tokenEstimate,
                null,
                null,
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
