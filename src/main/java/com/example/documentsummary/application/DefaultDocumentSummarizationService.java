package com.example.documentsummary.application;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.storage.StoredTemporaryFile;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.storage.exception.TemporaryStorageUnavailableException;
import com.example.documentsummary.job.view.CreatedSummaryJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class DefaultDocumentSummarizationService implements DocumentSummarizationService {

    private static final Logger log = LoggerFactory.getLogger(DefaultDocumentSummarizationService.class);

    private final TemporaryFileStorage temporaryFileStorage;
    private final UploadRequestValidator uploadRequestValidator;
    private final SummaryJobSubmissionService summaryJobSubmissionService;
    private final Clock clock;

    public DefaultDocumentSummarizationService(
            TemporaryFileStorage temporaryFileStorage,
            UploadRequestValidator uploadRequestValidator,
            SummaryJobSubmissionService summaryJobSubmissionService,
            Clock clock
    ) {
        this.temporaryFileStorage = temporaryFileStorage;
        this.uploadRequestValidator = uploadRequestValidator;
        this.summaryJobSubmissionService = summaryJobSubmissionService;
        this.clock = clock;
    }

    @Override
    public SubmittedSummaryJob submitForSummary(SubmitDocumentSummaryCommand command) {
        UUID jobId = UUID.randomUUID();

        var validation = uploadRequestValidator.validate(command.file());

        StoredTemporaryFile stored;
        try {
            stored = temporaryFileStorage.store(jobId, command.file());
        } catch (RuntimeException ex) {
            throw new TemporaryStorageUnavailableException("Temporary storage unavailable");
        }

        AiSummaryMode requestedMode = command.requestedMode();
        AiSelectionType selectionType = requestedMode != null ? AiSelectionType.MANUAL : AiSelectionType.AUTO;

        try {
            Instant processingNotBefore = clock.instant();

            CreateSummaryJobCommand jobCommand = new CreateSummaryJobCommand(
                    jobId,
                    command.file().getOriginalFilename(),
                    validation.contentType(),
                    validation.fileSizeBytes(),
                    stored.bucket(),
                    stored.key(),
                    stored.expiresAt(),
                    selectionType,
                    selectionType == AiSelectionType.MANUAL ? requestedMode : null
            );

            CreatedSummaryJob created = summaryJobSubmissionService.submit(jobCommand, processingNotBefore);

            return new SubmittedSummaryJob(
                    created.jobId(),
                    created.status(),
                    created.selectionType(),
                    created.requestedMode()
            );
        } catch (RuntimeException ex) {
            // Best-effort cleanup for durable upload object.
            try {
                temporaryFileStorage.delete(stored.bucket(), stored.key());
            } catch (RuntimeException cleanupEx) {
                log.warn("Failed to delete durable temporary file for jobId={}", jobId, cleanupEx);
            }
            throw ex;
        }
    }
}

