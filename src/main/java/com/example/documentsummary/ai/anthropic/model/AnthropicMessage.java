package com.example.documentsummary.ai.anthropic.model;

import java.util.Objects;

public record AnthropicMessage(
        String role,
        String content
) {
    public AnthropicMessage {
        role = Objects.requireNonNull(role, "role must not be null");
        content = Objects.requireNonNull(content, "content must not be null");

        role = role.trim();
        content = content.trim();

        if (role.isBlank()) {
            throw new IllegalArgumentException("role must not be blank");
        }
        if (content.isBlank()) {
            throw new IllegalArgumentException("content must not be blank");
        }
        if (!role.equals("user") && !role.equals("assistant")) {
            throw new IllegalArgumentException("role must be user or assistant");
        }
    }

    public static AnthropicMessage user(String content) {
        return new AnthropicMessage("user", content);
    }
}
