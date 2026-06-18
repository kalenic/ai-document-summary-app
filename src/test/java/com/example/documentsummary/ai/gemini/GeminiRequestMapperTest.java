package com.example.documentsummary.ai.gemini;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.gemini.model.GeminiGenerateContentRequest;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.profile.AiProfile;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.job.model.AiSelectionType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiRequestMapperTest {

    private final GeminiRequestMapper mapper = new GeminiRequestMapper();

    @Test
    void mapsSystemInstructionToSystemInstructionPartText() {
        GeminiGenerateContentRequest request = mapper.toGeminiRequest(summarizationRequest("source text"));

        assertThat(request.systemInstruction().parts().getFirst().text()).isEqualTo("system instruction");
        assertThat(request.systemInstruction().role()).isNull();
    }

    @Test
    void mapsUserInstructionAndSourceTextToUserContentPartText() {
        GeminiGenerateContentRequest request = mapper.toGeminiRequest(summarizationRequest("source text"));

        assertThat(request.contents()).hasSize(1);
        assertThat(request.contents().getFirst().role()).isEqualTo("user");
        assertThat(request.contents().getFirst().parts().getFirst().text())
                .isEqualTo("user instruction\n\nsource text");
    }

    @Test
    void mapsMaxOutputTokensFromSelectedProfile() {
        GeminiGenerateContentRequest request = mapper.toGeminiRequest(summarizationRequest("source text"));

        assertThat(request.generationConfig().maxOutputTokens()).isEqualTo(2000);
    }

    @Test
    void createsExactlyOneUserContent() {
        GeminiGenerateContentRequest request = mapper.toGeminiRequest(summarizationRequest("source text"));

        assertThat(request.contents()).hasSize(1);
        assertThat(request.contents().getFirst().role()).isEqualTo("user");
    }

    @Test
    void rejectsNullRequest() {
        assertThatThrownBy(() -> mapper.toGeminiRequest(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("request must not be null");
    }

    private static AiSummarizationRequest summarizationRequest(String sourceText) {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                AiProvider.GOOGLE_GEMINI,
                "gemini-3.5-flash",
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
