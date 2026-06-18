package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GeminiContent(
        String role,
        List<GeminiPart> parts
) {
    public GeminiContent {
        if (role != null) {
            role = role.trim();
            if (role.isBlank()) {
                throw new IllegalArgumentException("role must not be blank when provided");
            }
            if (!role.equals("user") && !role.equals("model") && !role.equals("system")) {
                throw new IllegalArgumentException("role must be user, model, or system");
            }
        }

        if (parts == null) {
            throw new IllegalArgumentException("parts must not be null");
        }

        parts = List.copyOf(parts);
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("parts must not be empty");
        }
    }

    public static GeminiContent system(String text) {
        return new GeminiContent(null, List.of(GeminiPart.text(text)));
    }

    public static GeminiContent user(String text) {
        return new GeminiContent("user", List.of(GeminiPart.text(text)));
    }
}
