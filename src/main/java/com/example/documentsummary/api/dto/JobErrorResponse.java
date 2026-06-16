package com.example.documentsummary.api.dto;

import com.example.documentsummary.job.model.SummaryJobErrorCode;

public record JobErrorResponse(
        SummaryJobErrorCode code,
        String message
) {
}

