package com.example.documentsummary.common;

import com.example.documentsummary.job.model.SummaryJobErrorCode;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SafeErrorMessageResolver {

    private static final Map<SummaryJobErrorCode, String> MESSAGES = Map.ofEntries(
            Map.entry(SummaryJobErrorCode.UNSUPPORTED_FILE_TYPE, "Unsupported file type"),
            Map.entry(SummaryJobErrorCode.INPUT_FILE_MISSING, "Input file missing"),
            Map.entry(SummaryJobErrorCode.OCR_NOT_SUPPORTED, "OCR is not supported for this file"),
            Map.entry(SummaryJobErrorCode.EXTRACTION_FAILED, "Failed to extract document content"),
            Map.entry(SummaryJobErrorCode.DOCUMENT_TOO_LARGE_TO_PROCESS, "Document is too large to process"),
            Map.entry(SummaryJobErrorCode.AI_PROVIDER_UNAVAILABLE, "AI provider unavailable"),
            Map.entry(SummaryJobErrorCode.AI_PROVIDER_RATE_LIMITED, "AI provider rate limited"),
            Map.entry(SummaryJobErrorCode.AI_PROCESSING_FAILED, "AI processing failed"),
            Map.entry(SummaryJobErrorCode.STORAGE_ERROR, "Temporary storage error"),
            Map.entry(SummaryJobErrorCode.PROCESSING_TIMEOUT, "Processing timed out"),
            Map.entry(SummaryJobErrorCode.INTERNAL_ERROR, "Internal error")
    );

    public String resolve(SummaryJobErrorCode code) {
        return MESSAGES.getOrDefault(code, "Processing failed");
    }
}

