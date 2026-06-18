package com.example.documentsummary.ai.profile;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiProfileTest {

    @Test
    void rejectsBlankProfileId() {
        assertThatThrownBy(() -> validBuilder().profileId(" ").build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("profileId must not be blank");
    }

    @Test
    void rejectsNullModeProviderAndModel() {
        assertThatThrownBy(() -> validBuilder().mode(null).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("mode must not be null");
        assertThatThrownBy(() -> validBuilder().provider(null).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("provider must not be null");
        assertThatThrownBy(() -> validBuilder().model(null).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("model must not be null");
    }

    @Test
    void rejectsNonPositiveMaxInputTokens() {
        assertThatThrownBy(() -> validBuilder().maxInputTokens(0).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxInputTokens must be positive");
    }

    @Test
    void rejectsNonPositiveMaxOutputTokens() {
        assertThatThrownBy(() -> validBuilder().maxOutputTokens(0).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxOutputTokens must be positive");
    }

    @Test
    void rejectsNonPositiveMaxTokensPerChunk() {
        assertThatThrownBy(() -> validBuilder().maxTokensPerChunk(0).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxTokensPerChunk must be positive");
    }

    @Test
    void rejectsNegativeOverlap() {
        assertThatThrownBy(() -> validBuilder().chunkOverlapTokens(-1).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkOverlapTokens must not be negative");
    }

    @Test
    void rejectsOverlapGreaterThanOrEqualToMaxTokensPerChunk() {
        assertThatThrownBy(() -> validBuilder().chunkOverlapTokens(1000).maxTokensPerChunk(1000).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkOverlapTokens must be smaller than maxTokensPerChunk");
    }

    @Test
    void rejectsNonPositivePriority() {
        assertThatThrownBy(() -> validBuilder().priority(0).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("priority must be positive");
    }

    @Test
    void acceptsValidProfile() {
        AiProfile profile = validBuilder().build();

        assertThat(profile.profileId()).isEqualTo("p1");
        assertThat(profile.mode()).isEqualTo(AiSummaryMode.STANDARD);
        assertThat(profile.provider()).isEqualTo(AiProvider.OPENAI);
        assertThat(profile.model()).isEqualTo("model-1");
        assertThat(profile.enabled()).isTrue();
    }

    private static Builder validBuilder() {
        return new Builder();
    }

    private static final class Builder {
        private String profileId = "p1";
        private AiSummaryMode mode = AiSummaryMode.STANDARD;
        private AiProvider provider = AiProvider.OPENAI;
        private String model = "model-1";
        private int maxInputTokens = 1000;
        private int maxOutputTokens = 500;
        private int maxTokensPerChunk = 1000;
        private int chunkOverlapTokens = 100;
        private int priority = 1;
        private boolean enabled = true;

        private Builder profileId(String profileId) {
            this.profileId = profileId;
            return this;
        }

        private Builder mode(AiSummaryMode mode) {
            this.mode = mode;
            return this;
        }

        private Builder provider(AiProvider provider) {
            this.provider = provider;
            return this;
        }

        private Builder model(String model) {
            this.model = model;
            return this;
        }

        private Builder maxInputTokens(int maxInputTokens) {
            this.maxInputTokens = maxInputTokens;
            return this;
        }

        private Builder maxOutputTokens(int maxOutputTokens) {
            this.maxOutputTokens = maxOutputTokens;
            return this;
        }

        private Builder maxTokensPerChunk(int maxTokensPerChunk) {
            this.maxTokensPerChunk = maxTokensPerChunk;
            return this;
        }

        private Builder chunkOverlapTokens(int chunkOverlapTokens) {
            this.chunkOverlapTokens = chunkOverlapTokens;
            return this;
        }

        private Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        private AiProfile build() {
            return new AiProfile(
                    profileId,
                    mode,
                    provider,
                    model,
                    maxInputTokens,
                    maxOutputTokens,
                    maxTokensPerChunk,
                    chunkOverlapTokens,
                    priority,
                    enabled
            );
        }
    }
}
