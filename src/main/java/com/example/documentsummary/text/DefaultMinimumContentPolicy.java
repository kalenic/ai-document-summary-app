package com.example.documentsummary.text;

import com.example.documentsummary.config.MinimumContentProperties;
import com.example.documentsummary.text.model.ContentMetrics;
import org.springframework.stereotype.Service;

@Service
public class DefaultMinimumContentPolicy implements MinimumContentPolicy {

    private final MinimumContentProperties properties;

    public DefaultMinimumContentPolicy(MinimumContentProperties properties) {
        this.properties = properties;
    }

    @Override
    public MinimumContentDecision evaluate(ContentMetrics metrics) {
        if (metrics.meaningfulCharacterCount() < properties.minMeaningfulCharacters()) {
            return MinimumContentDecision.NO_EXTRACTABLE_TEXT;
        }

        if (metrics.meaningfulCharacterCount() < properties.minSummarizableCharacters()
                || metrics.wordCount() < properties.minWords()
                || metrics.estimatedTokens() < properties.minEstimatedTokens()) {
            return MinimumContentDecision.INSUFFICIENT_CONTENT;
        }

        return MinimumContentDecision.PROCESSABLE;
    }
}
