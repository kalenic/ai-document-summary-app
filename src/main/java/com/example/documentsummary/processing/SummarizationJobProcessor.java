package com.example.documentsummary.processing;

import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.common.WorkerIdentityProvider;
import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.command.FailJobCommand;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.result.ClaimJobResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class SummarizationJobProcessor {

    private static final Logger log = LoggerFactory.getLogger(SummarizationJobProcessor.class);

    private final SummaryJobService summaryJobService;
    private final WorkerIdentityProvider workerIdentityProvider;
    private final SafeErrorMessageResolver safeErrorMessageResolver;

    public SummarizationJobProcessor(
            SummaryJobService summaryJobService,
            WorkerIdentityProvider workerIdentityProvider,
            SafeErrorMessageResolver safeErrorMessageResolver
    ) {
        this.summaryJobService = summaryJobService;
        this.workerIdentityProvider = workerIdentityProvider;
        this.safeErrorMessageResolver = safeErrorMessageResolver;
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

        // Temporary skeleton behavior only: this must be replaced by the extraction/text/AI pipeline
        // in the next phase. For now it prevents jobs from being left stuck in PROCESSING.
        summaryJobService.markFailed(jobId, new FailJobCommand(
                SummaryJobErrorCode.INTERNAL_ERROR,
                safeErrorMessageResolver.resolve(SummaryJobErrorCode.INTERNAL_ERROR),
                null,
                null,
                null,
                null,
                null,
                null,
                null
        ));
    }
}
