package com.example.documentsummary.ai.gemini.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiGenerateContentRequestTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rejectsNullSystemInstruction() {
        assertThatThrownBy(() -> new GeminiGenerateContentRequest(
                null,
                List.of(GeminiContent.user("user")),
                new GeminiGenerationConfig(100)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("systemInstruction must not be null");
    }

    @Test
    void rejectsNullContents() {
        assertThatThrownBy(() -> new GeminiGenerateContentRequest(
                GeminiContent.system("system"),
                null,
                new GeminiGenerationConfig(100)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("contents must not be null");
    }

    @Test
    void rejectsEmptyContents() {
        assertThatThrownBy(() -> new GeminiGenerateContentRequest(
                GeminiContent.system("system"),
                List.of(),
                new GeminiGenerationConfig(100)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("contents must not be empty");
    }

    @Test
    void rejectsNullGenerationConfig() {
        assertThatThrownBy(() -> new GeminiGenerateContentRequest(
                GeminiContent.system("system"),
                List.of(GeminiContent.user("user")),
                null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("generationConfig must not be null");
    }

    @Test
    void serializesExpectedJsonShape() throws Exception {
        GeminiGenerateContentRequest request = new GeminiGenerateContentRequest(
                GeminiContent.system("system instruction"),
                List.of(GeminiContent.user("user instruction\n\nsource text")),
                new GeminiGenerationConfig(1234)
        );

        String json = objectMapper.writeValueAsString(request);

        assertThat(json).contains("systemInstruction");
        assertThat(json).contains("contents");
        assertThat(json).contains("generationConfig");
        assertThat(json).contains("maxOutputTokens");
        assertThat(json).contains("\"role\":\"user\"");
        assertThat(json).contains("parts");
        assertThat(json).contains("text");
        assertThat(json).doesNotContain("\"role\":null");
    }
}
