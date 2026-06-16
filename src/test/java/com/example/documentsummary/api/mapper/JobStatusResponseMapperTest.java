package com.example.documentsummary.api.mapper;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;
import com.example.documentsummary.job.view.JobStatusView;
import com.example.documentsummary.support.TestClockConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JobStatusResponseMapperTest {

    private final JobStatusResponseMapper mapper = new JobStatusResponseMapper();

    @Test
    void mapsCompletedSummaryCreated() {
        UUID jobId = UUID.randomUUID();
        var view = new JobStatusView(
                jobId,
                SummaryJobStatus.COMPLETED,
                SummaryResultType.SUMMARY_CREATED,
                "summary text",
                null,
                null,
                AiSelectionType.AUTO,
                null,
                AiSummaryMode.STANDARD,
                AiProvider.OPENAI,
                "gpt-4o-mini",
                TestClockConfig.FIXED_INSTANT,
                TestClockConfig.FIXED_INSTANT,
                null,
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))
        );

        var response = mapper.map(view);

        assertThat(response.summary()).isEqualTo("summary text");
        assertThat(response.error()).isNull();
        assertThat(response.selectedProvider()).isEqualTo("OPENAI");
    }

    @Test
    void hidesSummaryForNoExtractableText() {
        var view = completedWithoutSummary(SummaryResultType.NO_EXTRACTABLE_TEXT);

        var response = mapper.map(view);

        assertThat(response.summary()).isNull();
        assertThat(response.error()).isNull();
    }

    @Test
    void hidesSummaryForInsufficientContent() {
        var view = completedWithoutSummary(SummaryResultType.INSUFFICIENT_CONTENT);

        var response = mapper.map(view);

        assertThat(response.summary()).isNull();
        assertThat(response.error()).isNull();
    }

    @Test
    void mapsFailedJobError() {
        UUID jobId = UUID.randomUUID();
        var view = new JobStatusView(
                jobId,
                SummaryJobStatus.FAILED,
                null,
                null,
                SummaryJobErrorCode.OCR_NOT_SUPPORTED,
                "OCR is not supported for this file",
                AiSelectionType.AUTO,
                null,
                null,
                null,
                null,
                TestClockConfig.FIXED_INSTANT,
                null,
                TestClockConfig.FIXED_INSTANT,
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))
        );

        var response = mapper.map(view);

        assertThat(response.error()).isNotNull();
        assertThat(response.error().code()).isEqualTo(SummaryJobErrorCode.OCR_NOT_SUPPORTED);
        assertThat(response.summary()).isNull();
    }

    private JobStatusView completedWithoutSummary(SummaryResultType resultType) {
        return new JobStatusView(
                UUID.randomUUID(),
                SummaryJobStatus.COMPLETED,
                resultType,
                null,
                null,
                null,
                AiSelectionType.AUTO,
                null,
                null,
                null,
                null,
                TestClockConfig.FIXED_INSTANT,
                TestClockConfig.FIXED_INSTANT,
                null,
                TestClockConfig.FIXED_INSTANT.plus(Duration.ofHours(24))
        );
    }
}
