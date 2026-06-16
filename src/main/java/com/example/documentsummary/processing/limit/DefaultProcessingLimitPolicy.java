package com.example.documentsummary.processing.limit;

import com.example.documentsummary.config.ProcessingLimitProperties;
import org.springframework.stereotype.Service;

@Service
public class DefaultProcessingLimitPolicy implements ProcessingLimitPolicy {

    private final ProcessingLimitProperties properties;

    public DefaultProcessingLimitPolicy(ProcessingLimitProperties properties) {
        this.properties = properties;
    }

    @Override
    public ProcessingLimitDecision evaluate(ProcessingLimitInput input) {
        Integer pageCount = input.extractionMetadata().pageCount();
        if (pageCount != null && pageCount > properties.maxPageCount()) {
            return ProcessingLimitDecision.TOO_LARGE;
        }

        if (input.contentMetrics().meaningfulCharacterCount() > properties.maxMeaningfulCharacters()) {
            return ProcessingLimitDecision.TOO_LARGE;
        }

        if (input.tokenEstimate().estimatedInputTokens() > properties.maxEstimatedInputTokens()) {
            return ProcessingLimitDecision.TOO_LARGE;
        }

        return ProcessingLimitDecision.ALLOWED;
    }
}
