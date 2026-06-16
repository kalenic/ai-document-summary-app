package com.example.documentsummary.text;

import com.example.documentsummary.text.model.ContentMetrics;
import com.example.documentsummary.text.model.NormalizedText;

public interface ContentMetricsCalculator {
    ContentMetrics calculate(NormalizedText normalizedText);
}
