package com.example.documentsummary.ai.prompt;

import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.job.model.AiSelectionType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultAiPromptFactoryTest {

    private final DefaultAiPromptFactory factory = new DefaultAiPromptFactory();

    @Test
    void singleDocumentPromptContainsSummarizeDocumentInstruction() {
        AiPrompt prompt = factory.createPrompt(new AiPromptRequest(
                validPlan(),
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                "Document body text.",
                null,
                null
        ));

        assertThat(prompt.userInstruction()).contains("Summarize the following document");
        assertThat(prompt.userInstruction()).contains("Document:");
        assertThat(prompt.sourceText()).isEqualTo("Document body text.");
    }

    @Test
    void singleDocumentPromptContainsSelectedModeAndProfileDetails() {
        AiPrompt prompt = factory.createPrompt(new AiPromptRequest(
                validPlan(),
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                "Document body text.",
                null,
                null
        ));

        assertThat(prompt.systemInstruction()).contains("Selected mode: STANDARD");
        assertThat(prompt.systemInstruction()).contains("Provider profile: profile-1");
        assertThat(prompt.systemInstruction()).contains("Model: gpt-4o-mini");
    }

    @Test
    void chunkSummaryPromptContainsChunkPosition() {
        AiPrompt prompt = factory.createPrompt(new AiPromptRequest(
                validPlan(),
                AiTaskType.CHUNK_SUMMARY,
                "Chunk body text.",
                1,
                3
        ));

        assertThat(prompt.userInstruction()).contains("This is chunk 2 of 3");
        assertThat(prompt.userInstruction()).contains("Summarize this document chunk");
        assertThat(prompt.sourceText()).isEqualTo("Chunk body text.");
    }

    @Test
    void finalCombinedPromptContainsCombineInstruction() {
        AiPrompt prompt = factory.createPrompt(new AiPromptRequest(
                validPlan(),
                AiTaskType.FINAL_COMBINED_SUMMARY,
                "chunk one summary\n\nchunk two summary",
                null,
                null
        ));

        assertThat(prompt.userInstruction()).contains("Combine the following chunk summaries");
        assertThat(prompt.userInstruction()).contains("Chunk summaries:");
        assertThat(prompt.sourceText()).isEqualTo("chunk one summary\n\nchunk two summary");
    }

    @Test
    void doesNotModifySourceTextExceptAiPromptTrimming() {
        String sourceText = "  preserved source text  ";
        AiPrompt prompt = factory.createPrompt(new AiPromptRequest(
                validPlan(),
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                sourceText,
                null,
                null
        ));

        assertThat(prompt.sourceText()).isEqualTo("preserved source text");
    }

    @Test
    void rejectsNullRequest() {
        assertThatThrownBy(() -> factory.createPrompt(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("request must not be null");
    }

    private static AiProcessingPlan validPlan() {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                AiProvider.OPENAI,
                "gpt-4o-mini",
                120_000,
                2_000,
                12_000,
                300,
                1,
                true
        );
        return new AiProcessingPlan(
                AiSummaryMode.STANDARD,
                AiSelectionType.AUTO,
                profile,
                new ChunkingPlan(12_000, 300, 100, 120)
        );
    }
}
