package com.example.documentsummary.api.mapper;

import com.example.documentsummary.api.dto.JobErrorResponse;
import com.example.documentsummary.api.dto.JobStatusResponse;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.view.JobStatusView;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class JobStatusResponseMapper {

    public JobStatusResponse map(JobStatusView view) {
        JobErrorResponse error = mapError(view);

        return new JobStatusResponse(
                view.jobId(),
                view.status(),
                view.resultType(),
                shouldReturnSummary(view) ? view.summary() : null,
                error,
                view.selectionType(),
                view.requestedMode(),
                view.selectedMode(),
                view.selectedProvider() != null ? view.selectedProvider().name() : null,
                view.selectedModel(),
                view.createdAt(),
                view.completedAt(),
                view.failedAt(),
                view.resultExpiresAt()
        );
    }

    private boolean shouldReturnSummary(JobStatusView view) {
        if (view.status() != SummaryJobStatus.COMPLETED) {
            return false;
        }
        if (view.resultType() == null) {
            return false;
        }
        // For v1, only SUMMARY_CREATED has summary text.
        return view.resultType() == SummaryResultType.SUMMARY_CREATED;
    }

    private JobErrorResponse mapError(JobStatusView view) {
        if (view.status() != SummaryJobStatus.FAILED) {
            return null;
        }
        if (view.errorCode() == null || view.errorMessage() == null) {
            return null;
        }
        SummaryJobErrorCode code = view.errorCode();
        return new JobErrorResponse(code, view.errorMessage());
    }
}

