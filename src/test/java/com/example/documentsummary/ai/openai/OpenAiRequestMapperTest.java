package com.example.documentsummary.ai.openai;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesRequest;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.job.model.AiSelectionType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiRequestMapperTest {

    private final OpenAiRequestMapper mapper = new OpenAiRequestMapper();

    @Test
    void mapsModelFromSelectedProfile() {
        OpenAiResponsesRequest request = mapper.toOpenAiRequest(summarizationRequest("source text"));

        assertThat(request.model()).isEqualTo("gpt-4o-mini");
    }

    @Test
    void mapsSystemInstructionToInstructions() {
        OpenAiResponsesRequest request = mapper.toOpenAiRequest(summarizationRequest("source text"));

        assertThat(request.instructions()).isEqualTo("system instruction");
    }

    @Test
    void mapsUserInstructionAndSourceTextToInput() {
        OpenAiResponsesRequest request = mapper.toOpenAiRequest(summarizationRequest("source text"));

        assertThat(request.input()).isEqualTo("user instruction\n\nsource text");
    }

    @Test
    void mapsMaxOutputTokensFromSelectedProfile() {
        OpenAiResponsesRequest request = mapper.toOpenAiRequest(summarizationRequest("source text"));

        assertThat(request.maxOutputTokens()).isEqualTo(2000);
    }

    @Test
    void rejectsNullRequest() {
        assertThatThrownBy(() -> mapper.toOpenAiRequest(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("request must not be null");
    }

    private static AiSummarizationRequest summarizationRequest(String sourceText) {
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
        AiProcessingPlan plan = new AiProcessingPlan(
                AiSummaryMode.STANDARD,
                AiSelectionType.AUTO,
                profile,
                new ChunkingPlan(12_000, 300, 100, 120)
        );
        AiPrompt prompt = new AiPrompt("system instruction", "user instruction", sourceText);
        return new AiSummarizationRequest(
                plan,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                prompt,
                null,
                null
        );
    }
}
