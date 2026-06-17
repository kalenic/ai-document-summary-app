package com.example.documentsummary.job;

import com.example.documentsummary.job.command.CompleteSummaryCommand;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.command.ScheduleRetryCommand;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.view.CreatedSummaryJob;
import com.example.documentsummary.job.view.JobStatusView;
import com.example.documentsummary.text.model.ContentMetrics;

import java.util.UUID;

public interface SummaryJobService {

    CreatedSummaryJob createPendingJob(CreateSummaryJobCommand command);

    JobStatusView getJobStatus(UUID jobId);

    ClaimJobResult tryClaimForProcessing(UUID jobId, String workerId);

    void markCompletedWithSummary(UUID jobId, CompleteSummaryCommand command);

    void markCompletedWithNoExtractableText(UUID jobId, ContentMetrics contentMetrics);

    void markCompletedWithInsufficientContent(UUID jobId, ContentMetrics contentMetrics);

    void markFailed(UUID jobId, FailJobCommand command);

    void scheduleRetry(UUID jobId, ScheduleRetryCommand command);

    int recoverStaleProcessingJobs();

    int expireOldResults();

    void markStorageDeleted(UUID jobId);

    int cleanupTerminalJobStorage();
}

