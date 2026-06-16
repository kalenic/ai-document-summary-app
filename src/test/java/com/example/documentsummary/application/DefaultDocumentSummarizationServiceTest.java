package com.example.documentsummary.application;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.view.CreatedSummaryJob;
import com.example.documentsummary.storage.StoredTemporaryFile;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.storage.exception.TemporaryStorageUnavailableException;
import com.example.documentsummary.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultDocumentSummarizationServiceTest {

    @Mock
    private TemporaryFileStorage temporaryFileStorage;

    @Mock
    private UploadRequestValidator uploadRequestValidator;

    @Mock
    private SummaryJobSubmissionService summaryJobSubmissionService;

    private final Clock clock = Clock.fixed(TestClockConfig.FIXED_INSTANT, java.time.ZoneOffset.UTC);

    private DefaultDocumentSummarizationService service;

    private MockMultipartFile file;

    @BeforeEach
    void setUp() {
        service = new DefaultDocumentSummarizationService(
                temporaryFileStorage,
                uploadRequestValidator,
                summaryJobSubmissionService,
                clock
        );
        file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello".getBytes());
    }

    @Test
    void generatesJobIdBeforeStorage() {
        stubHappyPath();

        service.submitForSummary(new SubmitDocumentSummaryCommand(file, null));

        ArgumentCaptor<UUID> jobIdCaptor = ArgumentCaptor.forClass(UUID.class);
        verify(temporaryFileStorage).store(jobIdCaptor.capture(), eq(file));
        assertThat(jobIdCaptor.getValue()).isNotNull();
    }

    @Test
    void validatesBeforeStorage() {
        stubHappyPath();

        service.submitForSummary(new SubmitDocumentSummaryCommand(file, null));

        var inOrder = inOrder(uploadRequestValidator, temporaryFileStorage);
        inOrder.verify(uploadRequestValidator).validate(file);
        inOrder.verify(temporaryFileStorage).store(any(), eq(file));
    }

    @Test
    void storesFileAndSubmitsJobTransaction() {
        stubHappyPath();

        service.submitForSummary(new SubmitDocumentSummaryCommand(file, null));

        verify(temporaryFileStorage).store(any(), eq(file));
        verify(summaryJobSubmissionService).submit(any(CreateSummaryJobCommand.class), eq(TestClockConfig.FIXED_INSTANT));
    }

    @Test
    void returnsSubmittedSummaryJobFields() {
        UUID jobId = UUID.randomUUID();
        when(uploadRequestValidator.validate(file))
                .thenReturn(new UploadRequestValidator.UploadValidation("doc.txt", "text/plain", 5));
        when(temporaryFileStorage.store(any(), eq(file)))
                .thenReturn(new StoredTemporaryFile("local", "summary-jobs/" + jobId + "/input",
                        TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))));
        when(summaryJobSubmissionService.submit(any(), any()))
                .thenReturn(new CreatedSummaryJob(jobId, SummaryJobStatus.PENDING, AiSelectionType.AUTO, null));

        SubmittedSummaryJob submitted = service.submitForSummary(new SubmitDocumentSummaryCommand(file, null));

        assertThat(submitted.jobId()).isEqualTo(jobId);
        assertThat(submitted.status()).isEqualTo(SummaryJobStatus.PENDING);
        assertThat(submitted.selectionType()).isEqualTo(AiSelectionType.AUTO);
        assertThat(submitted.requestedMode()).isNull();
    }

    @Test
    void usesManualSelectionWhenModeProvided() {
        UUID jobId = UUID.randomUUID();
        when(uploadRequestValidator.validate(file))
                .thenReturn(new UploadRequestValidator.UploadValidation("doc.txt", "text/plain", 5));
        when(temporaryFileStorage.store(any(), eq(file)))
                .thenReturn(new StoredTemporaryFile("local", "key", TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))));
        when(summaryJobSubmissionService.submit(any(), any()))
                .thenReturn(new CreatedSummaryJob(jobId, SummaryJobStatus.PENDING, AiSelectionType.MANUAL, AiSummaryMode.DEEP_ANALYSIS));

        SubmittedSummaryJob submitted = service.submitForSummary(
                new SubmitDocumentSummaryCommand(file, AiSummaryMode.DEEP_ANALYSIS)
        );

        assertThat(submitted.selectionType()).isEqualTo(AiSelectionType.MANUAL);
        assertThat(submitted.requestedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
    }

    @Test
    void deletesFileBestEffortWhenDbSubmissionFails() {
        when(uploadRequestValidator.validate(file))
                .thenReturn(new UploadRequestValidator.UploadValidation("doc.txt", "text/plain", 5));
        when(temporaryFileStorage.store(any(), eq(file)))
                .thenReturn(new StoredTemporaryFile("local", "summary-jobs/x/input",
                        TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))));
        when(summaryJobSubmissionService.submit(any(), any()))
                .thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> service.submitForSummary(new SubmitDocumentSummaryCommand(file, null)))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");

        verify(temporaryFileStorage).delete("local", "summary-jobs/x/input");
    }

    @Test
    void preservesOriginalExceptionWhenCleanupDeleteFails() {
        when(uploadRequestValidator.validate(file))
                .thenReturn(new UploadRequestValidator.UploadValidation("doc.txt", "text/plain", 5));
        when(temporaryFileStorage.store(any(), eq(file)))
                .thenReturn(new StoredTemporaryFile("local", "summary-jobs/x/input",
                        TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))));
        when(summaryJobSubmissionService.submit(any(), any()))
                .thenThrow(new RuntimeException("db down"));
        doThrow(new RuntimeException("delete failed"))
                .when(temporaryFileStorage).delete("local", "summary-jobs/x/input");

        assertThatThrownBy(() -> service.submitForSummary(new SubmitDocumentSummaryCommand(file, null)))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    void mapsStorageFailureToServiceUnavailable() {
        when(uploadRequestValidator.validate(file))
                .thenReturn(new UploadRequestValidator.UploadValidation("doc.txt", "text/plain", 5));
        when(temporaryFileStorage.store(any(), any()))
                .thenThrow(new TemporaryStorageUnavailableException("disk full"));

        assertThatThrownBy(() -> service.submitForSummary(new SubmitDocumentSummaryCommand(file, null)))
                .isInstanceOf(TemporaryStorageUnavailableException.class);
    }

    private void stubHappyPath() {
        when(uploadRequestValidator.validate(file))
                .thenReturn(new UploadRequestValidator.UploadValidation("doc.txt", "text/plain", 5));
        when(temporaryFileStorage.store(any(), eq(file)))
                .thenReturn(new StoredTemporaryFile("local", "summary-jobs/x/input",
                        TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))));
        when(summaryJobSubmissionService.submit(any(), any()))
                .thenReturn(new CreatedSummaryJob(UUID.randomUUID(), SummaryJobStatus.PENDING, AiSelectionType.AUTO, null));
    }
}
