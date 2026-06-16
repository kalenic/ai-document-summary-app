package com.example.documentsummary.processing;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.common.WorkerIdentityProvider;
import com.example.documentsummary.extraction.DocumentExtractor;
import com.example.documentsummary.extraction.exception.DocumentExtractionException;
import com.example.documentsummary.extraction.model.DocumentExtractionInput;
import com.example.documentsummary.extraction.model.DocumentExtractionMetadata;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.result.ClaimRejectionReason;
import com.example.documentsummary.job.view.ProcessingJobSnapshot;
import com.example.documentsummary.storage.ProcessingInputFile;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.storage.exception.InputFileMissingException;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    @TempDir
    Path tempDir;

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
                minimumContentPolicy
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
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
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
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
    }

    @Test
    void processableMarksFailedWithAiProcessingNotImplemented() throws Exception {
        stubExtraction(new ExtractedDocument(
                "This is enough text to be processable in a later phase.",
                false,
                new DocumentExtractionMetadata("text/plain", null, 55)
        ));
        ContentMetrics metrics = new ContentMetrics(55, 400, 60, 100);
        when(contentMetricsCalculator.calculate(any())).thenReturn(metrics);
        when(minimumContentPolicy.evaluate(metrics)).thenReturn(MinimumContentDecision.PROCESSABLE);

        processor.process(jobId);

        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        FailJobCommand command = commandCaptor.getValue();
        assertThat(command.errorCode()).isEqualTo(SummaryJobErrorCode.AI_PROCESSING_FAILED);
        assertThat(command.safeErrorMessage()).isEqualTo("AI summarization is not implemented yet.");
        assertThat(command.contentMetrics()).isEqualTo(metrics);
        verify(temporaryFileStorage).delete("local", jobSnapshot.storageKey());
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

    private void verifyFailure(SummaryJobErrorCode errorCode) {
        ArgumentCaptor<FailJobCommand> commandCaptor = ArgumentCaptor.forClass(FailJobCommand.class);
        verify(summaryJobService).markFailed(eq(jobId), commandCaptor.capture());
        assertThat(commandCaptor.getValue().errorCode()).isEqualTo(errorCode);
    }
}
