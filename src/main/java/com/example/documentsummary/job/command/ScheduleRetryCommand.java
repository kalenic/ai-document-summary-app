package com.example.documentsummary.job.command;

import com.example.documentsummary.job.model.SummaryJobErrorCode;

import java.time.Duration;

public record ScheduleRetryCommand(
        SummaryJobErrorCode lastErrorCode,
        String safeMessage,
        Duration delay
) {
}

