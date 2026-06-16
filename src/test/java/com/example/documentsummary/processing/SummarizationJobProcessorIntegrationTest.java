package com.example.documentsummary.processing;

import com.example.documentsummary.job.SummaryJobRepository;
import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.command.CreateSummaryJobCommand;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.result.ClaimJobResult;
import com.example.documentsummary.job.result.ClaimRejectionReason;
import com.example.documentsummary.support.PostgresIntegrationTest;
import com.example.documentsummary.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SummarizationJobProcessorIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private SummarizationJobProcessor summarizationJobProcessor;

    @Autowired
    private SummaryJobService summaryJobService;

    @Autowired
    private SummaryJobRepository summaryJobRepository;

    @BeforeEach
    void cleanDatabase() {
        summaryJobRepository.deleteAll();
    }

    @Test
    void duplicateProcessingAttemptsOnlyClaimOnce() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(new CreateSummaryJobCommand(
                jobId,
                "doc.txt",
                "text/plain",
                5L,
                "local",
                "summary-jobs/" + jobId + "/input",
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24)),
                AiSelectionType.AUTO,
                null
        ));

        ClaimJobResult first = summaryJobService.tryClaimForProcessing(jobId, "worker-a");
        ClaimJobResult second = summaryJobService.tryClaimForProcessing(jobId, "worker-b");

        assertThat(first).isInstanceOf(ClaimJobResult.Claimed.class);
        assertThat(second).isInstanceOf(ClaimJobResult.NotClaimed.class);
        assertThat(((ClaimJobResult.NotClaimed) second).reason()).isEqualTo(ClaimRejectionReason.NOT_PENDING);
    }

    @Test
    void processorHandlesDuplicateMessagesSafely() {
        UUID jobId = UUID.randomUUID();
        summaryJobService.createPendingJob(new CreateSummaryJobCommand(
                jobId,
                "doc.txt",
                "text/plain",
                5L,
                "local",
                "summary-jobs/" + jobId + "/input",
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24)),
                AiSelectionType.AUTO,
                null
        ));

        summarizationJobProcessor.process(jobId);
        summarizationJobProcessor.process(jobId);

        var status = summaryJobService.getJobStatus(jobId);
        assertThat(status.status()).isEqualTo(SummaryJobStatus.FAILED);
    }
}
