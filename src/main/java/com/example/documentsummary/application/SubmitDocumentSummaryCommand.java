package com.example.documentsummary.application;

import com.example.documentsummary.ai.model.AiSummaryMode;
import org.springframework.web.multipart.MultipartFile;

public record SubmitDocumentSummaryCommand(
        MultipartFile file,
        AiSummaryMode requestedMode
) {
}

