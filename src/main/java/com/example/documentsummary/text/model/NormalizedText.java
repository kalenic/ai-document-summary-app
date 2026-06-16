package com.example.documentsummary.text.model;

public record NormalizedText(String value) {
    public NormalizedText {
        value = value != null ? value : "";
    }
}
