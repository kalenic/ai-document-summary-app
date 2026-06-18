package com.example.documentsummary.ai.gemini.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiContentTest {

    @Test
    void rejectsNullParts() {
        assertThatThrownBy(() -> new GeminiContent("user", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("parts must not be null");
    }

    @Test
    void rejectsEmptyParts() {
        assertThatThrownBy(() -> new GeminiContent("user", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("parts must not be empty");
    }

    @Test
    void rejectsBlankRoleWhenProvided() {
        assertThatThrownBy(() -> new GeminiContent("  ", List.of(GeminiPart.text("text"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("role must not be blank when provided");
    }

    @Test
    void rejectsUnsupportedRole() {
        assertThatThrownBy(() -> new GeminiContent("assistant", List.of(GeminiPart.text("text"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("role must be user, model, or system");
    }

    @Test
    void allowsNullRoleForSystemInstruction() {
        GeminiContent content = new GeminiContent(null, List.of(GeminiPart.text("system text")));

        assertThat(content.role()).isNull();
        assertThat(content.parts()).hasSize(1);
    }

    @Test
    void trimsRole() {
        GeminiContent content = new GeminiContent("  user  ", List.of(GeminiPart.text("text")));

        assertThat(content.role()).isEqualTo("user");
    }

    @Test
    void systemFactoryCreatesContentWithoutRole() {
        GeminiContent content = GeminiContent.system("system instruction");

        assertThat(content.role()).isNull();
        assertThat(content.parts()).hasSize(1);
        assertThat(content.parts().getFirst().text()).isEqualTo("system instruction");
    }

    @Test
    void userFactoryCreatesUserContent() {
        GeminiContent content = GeminiContent.user("user text");

        assertThat(content.role()).isEqualTo("user");
        assertThat(content.parts()).hasSize(1);
        assertThat(content.parts().getFirst().text()).isEqualTo("user text");
    }
}
