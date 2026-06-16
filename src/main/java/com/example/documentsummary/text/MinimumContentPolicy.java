package com.example.documentsummary.text;

import com.example.documentsummary.text.model.ContentMetrics;

public interface MinimumContentPolicy {
    MinimumContentDecision evaluate(ContentMetrics metrics);
}
