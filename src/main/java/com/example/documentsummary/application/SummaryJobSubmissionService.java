package com.example.documentsummary.application;

import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.view.CreatedSummaryJob;
import com.example.documentsummary.outbox.summary.SummaryJobEventRecorder;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class SummaryJobSubmissionService {

    private final SummaryJobService summaryJobService;
    private final SummaryJobEventRecorder summaryJobEventRecorder;

    public SummaryJobSubmissionService(SummaryJobService summaryJobService, SummaryJobEventRecorder summaryJobEventRecorder) {
        this.summaryJobService = summaryJobService;
        this.summaryJobEventRecorder = summaryJobEventRecorder;
    }

    @Transactional
    public CreatedSummaryJob submit(CreateSummaryJobCommand command, Instant processingNotBefore) {
        CreatedSummaryJob job = summaryJobService.createPendingJob(command);
        summaryJobEventRecorder.recordProcessingRequested(job.jobId(), processingNotBefore);
        return job;
    }
}

