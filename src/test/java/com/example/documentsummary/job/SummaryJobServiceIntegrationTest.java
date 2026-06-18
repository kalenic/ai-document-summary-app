package com.example.documentsummary.job;

import com.example.documentsummary.ai.client.model.AiTokenUsage;
import com.example.documentsummary.ai.client.model.AiTokenUsageSource;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.processing.token.TokenEstimate;
import com.example.documentsummary.job.command.CompleteSummaryCommand;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.result.ClaimRejectionReason;
import com.example.documentsummary.job.view.StorageCleanupJobView;
import com.example.documentsummary.support.PostgresIntegrationTest;
import com.example.documentsummary.support.TestClockConfig;
import com.example.documentsummary.text.model.ContentMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SummaryJobServiceIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private SummaryJobService summaryJobService;

    @Autowired
    private SummaryJobRepository summaryJobRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void cleanDatabase() {
        summaryJobRepository.deleteAll();
    }

    @Test
    void createPendingJobInsertsPendingRow() {
        UUID jobId = UUID.randomUUID();

        var created = summaryJobService.createPendingJob(sampleCommand(jobId));

        assertThat(created.jobId()).isEqualTo(jobId);
        assertThat(created.status()).isEqualTo(SummaryJobStatus.PENDING);

        var status = summaryJobService.getJobStatus(jobId);
        assertThat(status.status()).isEqualTo(SummaryJobStatus.PENDING);
    }

    @Test
    void tryClaimForProcessingMovesPendingToProcessing() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(jobId));

        ClaimJobResult result = summaryJobService.tryClaimForProcessing(jobId, "worker-1");

        assertThat(result).isInstanceOf(ClaimJobResult.Claimed.class);
        assertThat(summaryJobService.getJobStatus(jobId).status()).isEqualTo(SummaryJobStatus.PROCESSING);
    }

    @Test
    void duplicateClaimReturnsNotClaimed() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(jobId));

        assertThat(summaryJobService.tryClaimForProcessing(jobId, "worker-1"))
                .isInstanceOf(ClaimJobResult.Claimed.class);
        ClaimJobResult second = summaryJobService.tryClaimForProcessing(jobId, "worker-2");

        assertThat(second).isInstanceOf(ClaimJobResult.NotClaimed.class);
        assertThat(((ClaimJobResult.NotClaimed) second).reason()).isEqualTo(ClaimRejectionReason.NOT_PENDING);
    }

    @Test
    void claimIncrementsAttemptCount() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(jobId));

        summaryJobService.tryClaimForProcessing(jobId, "worker-1");

        var job = summaryJobService.getJobStatus(jobId);
        assertThat(job.status()).isEqualTo(SummaryJobStatus.PROCESSING);
    }

    @Test
    void completeOnlyWorksFromProcessing() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(jobId));

        assertThatThrownBy(() -> summaryJobService.markCompletedWithSummary(jobId, completeCommand()))
                .isInstanceOf(InvalidJobStateTransitionException.class);

        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markCompletedWithSummary(jobId, completeCommand());

        var status = summaryJobService.getJobStatus(jobId);
        assertThat(status.status()).isEqualTo(SummaryJobStatus.COMPLETED);
        assertThat(status.resultType()).isEqualTo(SummaryResultType.SUMMARY_CREATED);
        assertThat(status.summary()).isEqualTo("final summary");

        var storedJob = requireStoredJob(jobId);
        assertThat(storedJob.getExtractedCharacterCount()).isEqualTo(100);
        assertThat(storedJob.getExtractedWordCount()).isEqualTo(20);
        assertThat(storedJob.getEstimatedInputTokens()).isEqualTo(25);
        assertThat(storedJob.getEstimatedOutputTokens()).isEqualTo(50);
        assertThat(storedJob.getAiInputTokens()).isEqualTo(100);
        assertThat(storedJob.getAiOutputTokens()).isEqualTo(20);
        assertThat(storedJob.getAiTotalTokens()).isEqualTo(130);
        assertThat(storedJob.getAiTokenUsageSource()).isEqualTo(AiTokenUsageSource.PROVIDER_REPORTED);
        assertThat(storedJob.getChunkCount()).isEqualTo(1);
        assertThat(storedJob.getAiCallCount()).isEqualTo(1);
        assertThat(storedJob.getSelectedMode()).isEqualTo(AiSummaryMode.STANDARD);
        assertThat(storedJob.getSelectedAiProvider()).isEqualTo(AiProvider.OPENAI);
        assertThat(storedJob.getSelectedAiModel()).isEqualTo("gpt-4o-mini");
        assertThat(storedJob.getSummaryText()).isEqualTo("final summary");
        assertThat(storedJob.getErrorCode()).isNull();
        assertThat(storedJob.getErrorMessage()).isNull();
        assertThat(storedJob.getCompletedAt()).isNotNull();
        assertThat(storedJob.getResultExpiresAt()).isNotNull();
        assertThat(storedJob.getProcessingOwner()).isNull();
        assertThat(storedJob.getProcessingLockExpiresAt()).isNull();
    }

    @Test
    void failOnlyWorksFromProcessing() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(jobId));

        assertThatThrownBy(() -> summaryJobService.markFailed(jobId, failCommand()))
                .isInstanceOf(InvalidJobStateTransitionException.class);

        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markFailed(jobId, failCommand());

        var status = summaryJobService.getJobStatus(jobId);
        assertThat(status.status()).isEqualTo(SummaryJobStatus.FAILED);
        assertThat(status.errorCode()).isEqualTo(SummaryJobErrorCode.INTERNAL_ERROR);
    }

    @Test
    void completedWithoutSummaryStoresTotalCharacterCount() {
        UUID jobId = UUID.randomUUID();
        ContentMetrics metrics = new ContentMetrics(100, 80, 20, 25);

        summaryJobService.createPendingJob(sampleCommand(jobId));
        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markCompletedWithNoExtractableText(jobId, metrics);

        var storedJob = requireStoredJob(jobId);
        assertThat(storedJob.getExtractedCharacterCount()).isEqualTo(100);
        assertThat(storedJob.getExtractedWordCount()).isEqualTo(20);
        assertThat(storedJob.getEstimatedInputTokens()).isEqualTo(25);
    }

    @Test
    void failedJobStoresTotalCharacterCountFromMetrics() {
        UUID jobId = UUID.randomUUID();
        ContentMetrics metrics = new ContentMetrics(100, 80, 20, 25);

        summaryJobService.createPendingJob(sampleCommand(jobId));
        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markFailed(jobId, new FailJobCommand(
                SummaryJobErrorCode.AI_PROCESSING_FAILED,
                "AI processing failed",
                metrics,
                new TokenEstimate(25),
                null,
                null,
                null,
                null,
                null
        ));

        var storedJob = requireStoredJob(jobId);
        assertThat(storedJob.getExtractedCharacterCount()).isEqualTo(100);
        assertThat(storedJob.getExtractedWordCount()).isEqualTo(20);
        assertThat(storedJob.getEstimatedInputTokens()).isEqualTo(25);
    }

    @Test
    void failedJobStoresChunkAndAiCallCountsWhenProvided() {
        UUID jobId = UUID.randomUUID();
        ContentMetrics metrics = new ContentMetrics(100, 80, 20, 25);

        summaryJobService.createPendingJob(sampleCommand(jobId));
        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markFailed(jobId, new FailJobCommand(
                SummaryJobErrorCode.AI_PROCESSING_FAILED,
                "AI processing failed",
                metrics,
                new TokenEstimate(25),
                3,
                4,
                null,
                null,
                null
        ));

        var storedJob = requireStoredJob(jobId);
        assertThat(storedJob.getChunkCount()).isEqualTo(3);
        assertThat(storedJob.getAiCallCount()).isEqualTo(4);
    }

    @Test
    void failedJobStoresSelectedAiFieldsWhenProvided() {
        UUID jobId = UUID.randomUUID();
        ContentMetrics metrics = new ContentMetrics(100, 80, 20, 25);

        summaryJobService.createPendingJob(sampleCommand(jobId));
        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markFailed(jobId, new FailJobCommand(
                SummaryJobErrorCode.AI_PROCESSING_FAILED,
                "AI processing failed",
                metrics,
                new TokenEstimate(25),
                3,
                4,
                AiSummaryMode.DEEP_ANALYSIS,
                AiProvider.OPENAI,
                "gpt-4o"
        ));

        var storedJob = requireStoredJob(jobId);
        assertThat(storedJob.getSelectedMode()).isEqualTo(AiSummaryMode.DEEP_ANALYSIS);
        assertThat(storedJob.getSelectedAiProvider()).isEqualTo(AiProvider.OPENAI);
        assertThat(storedJob.getSelectedAiModel()).isEqualTo("gpt-4o");
        assertThat(storedJob.getEstimatedInputTokens()).isEqualTo(25);
        assertThat(storedJob.getChunkCount()).isEqualTo(3);
        assertThat(storedJob.getAiCallCount()).isEqualTo(4);
    }

    @Test
    void getJobStatusThrowsForUnknownJob() {
        assertThatThrownBy(() -> summaryJobService.getJobStatus(UUID.randomUUID()))
                .isInstanceOf(JobNotFoundException.class);
    }

    @Test
    void markStorageDeletedSetsStorageDeletedAtOnStoredJob() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(jobId));
        summaryJobService.tryClaimForProcessing(jobId, "worker-1");
        summaryJobService.markCompletedWithSummary(jobId, completeCommand());

        summaryJobService.markStorageDeleted(jobId);

        var storedJob = requireStoredJob(jobId);
        assertThat(storedJob.getStorageDeletedAt()).isEqualTo(TestClockConfig.FIXED_INSTANT);
    }

    @Test
    void findTerminalJobsWithUndeletedStorageReturnsOnlyCompletedAndFailedJobs() {
        UUID completedId = UUID.randomUUID();
        UUID failedId = UUID.randomUUID();
        UUID pendingId = UUID.randomUUID();

        summaryJobService.createPendingJob(sampleCommand(completedId));
        summaryJobService.tryClaimForProcessing(completedId, "worker-1");
        summaryJobService.markCompletedWithSummary(completedId, completeCommand());

        summaryJobService.createPendingJob(sampleCommand(failedId));
        summaryJobService.tryClaimForProcessing(failedId, "worker-1");
        summaryJobService.markFailed(failedId, failCommand());

        summaryJobService.createPendingJob(sampleCommand(pendingId));

        List<StorageCleanupJobView> jobs = summaryJobRepository.findTerminalJobsWithUndeletedStorage(
                PageRequest.of(0, 10)
        );

        assertThat(jobs).extracting(StorageCleanupJobView::jobId)
                .containsExactlyInAnyOrder(completedId, failedId);
    }

    @Test
    void findTerminalJobsWithUndeletedStorageExcludesRowsWithStorageDeletedAt() {
        UUID completedId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(completedId));
        summaryJobService.tryClaimForProcessing(completedId, "worker-1");
        summaryJobService.markCompletedWithSummary(completedId, completeCommand());
        summaryJobService.markStorageDeleted(completedId);

        List<StorageCleanupJobView> jobs = summaryJobRepository.findTerminalJobsWithUndeletedStorage(
                PageRequest.of(0, 10)
        );

        assertThat(jobs).isEmpty();
    }

    @Test
    void expireOldResultsDoesNotDeleteTerminalJobWithUndeletedStorage() {
        UUID completedId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(completedId));
        summaryJobService.tryClaimForProcessing(completedId, "worker-1");
        summaryJobService.markCompletedWithSummary(completedId, completeCommand());

        SummaryJob job = requireStoredJob(completedId);
        job.setResultExpiresAt(TestClockConfig.FIXED_INSTANT.minusSeconds(1));
        summaryJobRepository.save(job);

        int deleted = summaryJobService.expireOldResults();

        assertThat(deleted).isZero();
        assertThat(summaryJobRepository.findById(completedId)).isPresent();
    }

    @Test
    void expireOldResultsDeletesTerminalJobWhenStorageAlreadyDeleted() {
        UUID completedId = UUID.randomUUID();
        summaryJobService.createPendingJob(sampleCommand(completedId));
        summaryJobService.tryClaimForProcessing(completedId, "worker-1");
        summaryJobService.markCompletedWithSummary(completedId, completeCommand());
        summaryJobService.markStorageDeleted(completedId);

        SummaryJob job = requireStoredJob(completedId);
        job.setResultExpiresAt(TestClockConfig.FIXED_INSTANT.minusSeconds(1));
        summaryJobRepository.save(job);

        int deleted = summaryJobService.expireOldResults();

        assertThat(deleted).isEqualTo(1);
        assertThat(summaryJobRepository.findById(completedId)).isEmpty();
    }

    @Test
    void deleteExpiredTerminalJobsDeletesByBatchUsingPostgresqlQuery() {
        UUID completedId = UUID.randomUUID();
        UUID failedId = UUID.randomUUID();

        summaryJobService.createPendingJob(sampleCommand(completedId));
        summaryJobService.tryClaimForProcessing(completedId, "worker-1");
        summaryJobService.markCompletedWithSummary(completedId, completeCommand());
        summaryJobService.markStorageDeleted(completedId);

        summaryJobService.createPendingJob(sampleCommand(failedId));
        summaryJobService.tryClaimForProcessing(failedId, "worker-1");
        summaryJobService.markFailed(failedId, failCommand());
        summaryJobService.markStorageDeleted(failedId);

        int deleted = transactionTemplate.execute(status -> summaryJobRepository.deleteExpiredTerminalJobs(
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(25)),
                10
        ));

        assertThat(deleted).isEqualTo(2);
        UUID firstJobId = Objects.requireNonNull(completedId, "firstJobId must not be null");
        UUID secondJobId = Objects.requireNonNull(failedId, "secondJobId must not be null");
        assertThat(summaryJobRepository.findById(firstJobId)).isEmpty();
        assertThat(summaryJobRepository.findById(secondJobId)).isEmpty();
    }

    private CreateSummaryJobCommand sampleCommand(UUID jobId) {
        return new CreateSummaryJobCommand(
                jobId,
                "doc.txt",
                "text/plain",
                11L,
                "local",
                "summary-jobs/" + jobId + "/input",
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24)),
                AiSelectionType.AUTO,
                null
        );
    }

    private CompleteSummaryCommand completeCommand() {
        return new CompleteSummaryCommand(
                "final summary",
                AiSummaryMode.STANDARD,
                AiProvider.OPENAI,
                "gpt-4o-mini",
                new ContentMetrics(100, 80, 20, 25),
                new TokenEstimate(25),
                1,
                1,
                50,
                AiTokenUsage.providerReported(100, 20, 130)
        );
    }

    private FailJobCommand failCommand() {
        return new FailJobCommand(
                SummaryJobErrorCode.INTERNAL_ERROR,
                "Internal error",
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    private SummaryJob requireStoredJob(UUID jobId) {
        UUID nonNullJobId = Objects.requireNonNull(jobId, "jobId must not be null");
        return summaryJobRepository.findById(nonNullJobId).orElseThrow();
    }
}
