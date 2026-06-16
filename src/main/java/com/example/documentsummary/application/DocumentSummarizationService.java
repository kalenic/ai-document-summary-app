package com.example.documentsummary.application;

public interface DocumentSummarizationService {
    SubmittedSummaryJob submitForSummary(SubmitDocumentSummaryCommand command);
}

