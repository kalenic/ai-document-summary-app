package com.example.documentsummary.ai.summary;

import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.summary.model.GeneratedSummary;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.processing.deadline.ProcessingDeadline;

import java.util.List;

public interface SummaryGenerationService {
    GeneratedSummary generateSummary(
            AiProcessingPlan processingPlan,
            List<DocumentChunk> chunks,
            ProcessingDeadline deadline
    );
}
