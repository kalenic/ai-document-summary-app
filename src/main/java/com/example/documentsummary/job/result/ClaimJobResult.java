package com.example.documentsummary.job.result;

import com.example.documentsummary.job.view.ProcessingJobSnapshot;

public sealed interface ClaimJobResult permits ClaimJobResult.Claimed, ClaimJobResult.NotClaimed {

    record Claimed(ProcessingJobSnapshot job) implements ClaimJobResult {
    }

    record NotClaimed(ClaimRejectionReason reason) implements ClaimJobResult {
    }
}

