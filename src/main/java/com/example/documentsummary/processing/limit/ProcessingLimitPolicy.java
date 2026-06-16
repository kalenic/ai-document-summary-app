package com.example.documentsummary.processing.limit;

public interface ProcessingLimitPolicy {
    ProcessingLimitDecision evaluate(ProcessingLimitInput input);
}
