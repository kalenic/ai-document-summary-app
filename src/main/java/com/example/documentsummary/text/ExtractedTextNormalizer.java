package com.example.documentsummary.text;

import com.example.documentsummary.text.model.NormalizedText;

public interface ExtractedTextNormalizer {
    NormalizedText normalize(String rawText);
}
