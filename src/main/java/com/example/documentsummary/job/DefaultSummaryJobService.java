package com.example.documentsummary.job;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.config.MaintenanceProperties;
import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.job.command.CompleteSummaryCommand;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.command.ScheduleRetryCommand;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.result.ClaimRejectionReason;
import com.example.documentsummary.job.view.CreatedSummaryJob;
import com.example.documentsummary.job.view.JobStatusView;
import com.example.documentsummary.job.view.ProcessingJobSnapshot;
import com.example.documentsummary.outbox.summary.SummaryJobEventRecorder;
import com.example.documentsummary.text.model.ContentMetrics;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class DefaultSummaryJobService implements SummaryJobService {

    private final SummaryJobRepository summaryJobRepository;
    private final SummaryJobEventRecorder summaryJobEventRecorder;
    private final MaintenanceProperties maintenanceProperties;
    private final SafeErrorMessageResolver safeErrorMessageResolver;
    private final Clock clock;

    public DefaultSummaryJobService(
            SummaryJobRepository summaryJobRepository,
            SummaryJobEventRecorder summaryJobEventRecorder,
            MaintenanceProperties maintenanceProperties,
            SafeErrorMessageResolver safeErrorMessageResolver,
            Clock clock
    ) {
        this.summaryJobRepository = summaryJobRepository;
        this.summaryJobEventRecorder = summaryJobEventRecorder;
        this.maintenanceProperties = maintenanceProperties;
        this.safeErrorMessageResolver = safeErrorMessageResolver;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CreatedSummaryJob createPendingJob(CreateSummaryJobCommand command) {
        Instant now = clock.instant();

        var job = new SummaryJob();
        job.setId(command.jobId());
        job.setStatus(SummaryJobStatus.PENDING);

        job.setResultType(null);
        job.setErrorCode(null);
        job.setErrorMessage(null);

        job.setOriginalFilename(command.originalFilename());
        job.setContentType(command.contentType());
        job.setFileSizeBytes(command.fileSizeBytes());

        job.setStorageBucket(command.storageBucket());
        job.setStorageKey(command.storageKey());
        job.setStorageExpiresAt(command.storageExpiresAt());
        job.setStorageDeletedAt(null);

        job.setSelectionType(command.selectionType());
        job.setRequestedMode(command.requestedMode());
        job.setSelectedMode(null);
        job.setSelectedAiProvider(null);
        job.setSelectedAiModel(null);

        job.setSummaryText(null);

        job.setExtractedCharacterCount(null);
        job.setExtractedWordCount(null);
        job.setEstimatedInputTokens(null);
        job.setEstimatedOutputTokens(null);
        job.setChunkCount(null);
        job.setAiCallCount(null);

        job.setAttemptCount(0);
        job.setMaxAttempts(maintenanceProperties.maxAttempts());

        job.setProcessingOwner(null);
        job.setProcessingLockExpiresAt(null);

        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        job.setStartedAt(null);
        job.setCompletedAt(null);
        job.setFailedAt(null);
        job.setResultExpiresAt(null);

        job.setVersion(0);

        summaryJobRepository.save(job);

        return new CreatedSummaryJob(job.getId(), job.getStatus(), job.getSelectionType(), job.getRequestedMode());
    }

    @Override
    public JobStatusView getJobStatus(UUID jobId) {
        UUID nonNullJobId = Objects.requireNonNull(jobId, "jobId must not be null");
        Instant now = clock.instant();
        var job = summaryJobRepository.findById(nonNullJobId)
                .orElseThrow(() -> new JobNotFoundException(nonNullJobId));

        if ((job.getStatus() == SummaryJobStatus.COMPLETED || job.getStatus() == SummaryJobStatus.FAILED)
                && job.getResultExpiresAt() != null
                && job.getResultExpiresAt().isBefore(now)) {
            throw new JobNotFoundException(nonNullJobId);
        }

        return new JobStatusView(
                job.getId(),
                job.getStatus(),
                job.getResultType(),
                job.getSummaryText(),
                job.getErrorCode(),
                job.getErrorMessage(),
                job.getSelectionType(),
                job.getRequestedMode(),
                job.getSelectedMode(),
                job.getSelectedAiProvider(),
                job.getSelectedAiModel(),
                job.getCreatedAt(),
                job.getCompletedAt(),
                job.getFailedAt(),
                job.getResultExpiresAt()
        );
    }

    @Override
    @Transactional
    public ClaimJobResult tryClaimForProcessing(UUID jobId, String workerId) {
        UUID nonNullJobId = Objects.requireNonNull(jobId, "jobId must not be null");
        String nonNullWorkerId = Objects.requireNonNull(workerId, "workerId must not be null");
        Instant now = clock.instant();
        Instant lockExpiresAt = now.plus(maintenanceProperties.processingLockTimeout());

        int updated = summaryJobRepository.tryClaimForProcessing(nonNullJobId, nonNullWorkerId, lockExpiresAt, now);
        if (updated == 1) {
            var job = summaryJobRepository.findById(nonNullJobId)
                    .orElseThrow(() -> new JobNotFoundException(nonNullJobId));
            return new ClaimJobResult.Claimed(
                    new ProcessingJobSnapshot(
                            job.getId(),
                            job.getOriginalFilename(),
                            job.getStorageBucket(),
                            job.getStorageKey(),
                            job.getContentType(),
                            job.getFileSizeBytes(),
                            job.getSelectionType(),
                            job.getRequestedMode()
                    )
            );
        }

        var existing = summaryJobRepository.findById(nonNullJobId);
        if (existing.isEmpty()) {
            return new ClaimJobResult.NotClaimed(ClaimRejectionReason.NOT_FOUND);
        }
        var job = existing.get();
        if (job.getStatus() != SummaryJobStatus.PENDING) {
            return new ClaimJobResult.NotClaimed(ClaimRejectionReason.NOT_PENDING);
        }
        if (job.getAttemptCount() >= job.getMaxAttempts()) {
            return new ClaimJobResult.NotClaimed(ClaimRejectionReason.MAX_ATTEMPTS_REACHED);
        }
        // Defensive fallback
        return new ClaimJobResult.NotClaimed(ClaimRejectionReason.NOT_PENDING);
    }

    @Override
    @Transactional
    public void markCompletedWithSummary(UUID jobId, CompleteSummaryCommand command) {
        Instant now = clock.instant();
        Instant resultExpiresAt = now.plus(maintenanceProperties.resultTtl());

        int updated = summaryJobRepository.markCompletedWithSummary(
                jobId,
                command.summaryText(),
                command.contentMetrics().meaningfulCharacterCount(),
                command.contentMetrics().wordCount(),
                command.tokenEstimate().estimatedInputTokens(),
                command.estimatedOutputTokens(),
                command.chunkCount(),
                command.aiCallCount(),
                command.selectedMode().name(),
                command.selectedProvider().name(),
                command.selectedModel(),
                now,
                resultExpiresAt
        );
        if (updated == 0) {
            throw new InvalidJobStateTransitionException("Could not transition job to COMPLETED: " + jobId);
        }
    }

    @Override
    @Transactional
    public void markCompletedWithNoExtractableText(UUID jobId, ContentMetrics contentMetrics) {
        markCompletedWithoutSummary(jobId, SummaryResultType.NO_EXTRACTABLE_TEXT.name(), contentMetrics);
    }

    @Override
    @Transactional
    public void markCompletedWithInsufficientContent(UUID jobId, ContentMetrics contentMetrics) {
        markCompletedWithoutSummary(jobId, SummaryResultType.INSUFFICIENT_CONTENT.name(), contentMetrics);
    }

    private void markCompletedWithoutSummary(UUID jobId, String resultType, ContentMetrics contentMetrics) {
        Instant now = clock.instant();
        Instant resultExpiresAt = now.plus(maintenanceProperties.resultTtl());

        int updated = summaryJobRepository.markCompletedWithoutSummary(
                jobId,
                resultType,
                contentMetrics.meaningfulCharacterCount(),
                contentMetrics.wordCount(),
                contentMetrics.estimatedTokens(),
                now,
                resultExpiresAt
        );
        if (updated == 0) {
            throw new InvalidJobStateTransitionException("Could not transition job to COMPLETED: " + jobId);
        }
    }

    @Override
    @Transactional
    public void markFailed(UUID jobId, FailJobCommand command) {
        Instant now = clock.instant();
        Instant resultExpiresAt = now.plus(maintenanceProperties.failedResultTtl());

        Integer meaningfulCharacterCount = command.contentMetrics() != null ? command.contentMetrics().meaningfulCharacterCount() : null;
        Integer wordCount = command.contentMetrics() != null ? command.contentMetrics().wordCount() : null;
        Integer estimatedInputTokens = command.tokenEstimate() != null ? command.tokenEstimate().estimatedInputTokens() : null;

        String selectedMode = command.selectedMode() != null ? command.selectedMode().name() : null;
        String selectedProvider = command.selectedProvider() != null ? command.selectedProvider().name() : null;
        String selectedModel = command.selectedModel();

        int updated = summaryJobRepository.markFailed(
                jobId,
                command.errorCode().name(),
                command.safeErrorMessage(),
                meaningfulCharacterCount,
                wordCount,
                estimatedInputTokens,
                command.chunkCount(),
                command.aiCallCount(),
                selectedMode,
                selectedProvider,
                selectedModel,
                now,
                resultExpiresAt
        );
        if (updated == 0) {
            throw new InvalidJobStateTransitionException("Could not transition job to FAILED: " + jobId);
        }
    }

    @Override
    @Transactional
    public void scheduleRetry(UUID jobId, ScheduleRetryCommand command) {
        UUID nonNullJobId = Objects.requireNonNull(jobId, "jobId must not be null");
        ScheduleRetryCommand nonNullCommand = Objects.requireNonNull(command, "command must not be null");
        Instant now = clock.instant();
        var job = summaryJobRepository.findById(nonNullJobId)
                .orElseThrow(() -> new JobNotFoundException(nonNullJobId));

        if (job.getStatus() != SummaryJobStatus.PROCESSING) {
            throw new InvalidJobStateTransitionException("Job is not in PROCESSING state: " + nonNullJobId);
        }

        if (job.getAttemptCount() < job.getMaxAttempts()) {
            int updated = summaryJobRepository.resetToPendingForRetry(nonNullJobId, now);
            if (updated == 0) {
                throw new InvalidJobStateTransitionException("Could not transition job to PENDING for retry: " + nonNullJobId);
            }

            Instant nextAttemptAt = now.plus(nonNullCommand.delay());
            summaryJobEventRecorder.recordProcessingRequested(nonNullJobId, nextAttemptAt);
            return;
        }

        // Attempts exhausted
        markFailed(nonNullJobId, new FailJobCommand(
                nonNullCommand.lastErrorCode(),
                nonNullCommand.safeMessage(),
                null,
                null,
                null,
                null,
                null,
                null,
                null
        ));
    }

    @Override
    @Transactional
    public int recoverStaleProcessingJobs() {
        Instant now = clock.instant();

        int batchSize = maintenanceProperties.staleProcessingRecovery().batchSize();
        List<SummaryJob> stale = summaryJobRepository.findStaleProcessingJobs(now, batchSize);

        int recovered = 0;
        for (SummaryJob job : stale) {
            if (job.getAttemptCount() < job.getMaxAttempts()) {
                int updated = summaryJobRepository.resetToPendingForRetry(job.getId(), now);
                if (updated == 0) {
                    throw new InvalidJobStateTransitionException("Could not reset stale job to PENDING: " + job.getId());
                }

                Instant nextAttemptAt = now.plus(maintenanceProperties.staleProcessingRecovery().retryDelay());
                summaryJobEventRecorder.recordProcessingRequested(job.getId(), nextAttemptAt);
            } else {
                markFailed(job.getId(), new FailJobCommand(
                        SummaryJobErrorCode.PROCESSING_TIMEOUT,
                        safeErrorMessageResolver.resolve(SummaryJobErrorCode.PROCESSING_TIMEOUT),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null
                ));
            }
            recovered++;
        }

        return recovered;
    }

    @Override
    @Transactional
    public int expireOldResults() {
        Instant now = clock.instant();
        int batchSize = maintenanceProperties.expiredResultCleanup().batchSize();
        return summaryJobRepository.deleteExpiredTerminalJobs(now, batchSize);
    }
}

