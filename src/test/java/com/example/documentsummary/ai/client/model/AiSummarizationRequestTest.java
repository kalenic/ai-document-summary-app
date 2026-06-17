package com.example.documentsummary.ai.client.model;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.job.model.AiSelectionType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiSummarizationRequestTest {

    @Test
    void rejectsNullProcessingPlan() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                null,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                "input",
                null,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("processingPlan must not be null");
    }

    @Test
    void rejectsNullTaskType() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                null,
                "input",
                null,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("taskType must not be null");
    }

    @Test
    void rejectsNullInputText() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                null,
                null,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("inputText must not be null");
    }

    @Test
    void rejectsBlankInputText() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                " ",
                null,
                null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("inputText must not be blank");
    }

    @Test
    void chunkSummaryRequiresChunkIndex() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.CHUNK_SUMMARY,
                "chunk text",
                null,
                3
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("chunkIndex must not be null for CHUNK_SUMMARY");
    }

    @Test
    void chunkSummaryRequiresTotalChunks() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.CHUNK_SUMMARY,
                "chunk text",
                0,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("totalChunks must not be null for CHUNK_SUMMARY");
    }

    @Test
    void chunkSummaryRejectsNegativeChunkIndex() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.CHUNK_SUMMARY,
                "chunk text",
                -1,
                3
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkIndex must not be negative");
    }

    @Test
    void chunkSummaryRejectsNonPositiveTotalChunks() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.CHUNK_SUMMARY,
                "chunk text",
                0,
                0
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("totalChunks must be positive");
    }

    @Test
    void chunkSummaryRejectsChunkIndexGreaterThanOrEqualTotalChunks() {
        assertThatThrownBy(() -> new AiSummarizationRequest(
                validPlan(),
                AiTaskType.CHUNK_SUMMARY,
                "chunk text",
                3,
                3
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkIndex must be smaller than totalChunks");
    }

    @Test
    void nonChunkTasksClearChunkIndexAndTotalChunks() {
        AiSummarizationRequest request = new AiSummarizationRequest(
                validPlan(),
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                "input",
                1,
                2
        );

        assertThat(request.chunkIndex()).isNull();
        assertThat(request.totalChunks()).isNull();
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
