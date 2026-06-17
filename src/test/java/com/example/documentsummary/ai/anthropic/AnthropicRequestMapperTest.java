package com.example.documentsummary.ai.anthropic;

import com.example.documentsummary.ai.anthropic.model.AnthropicMessage;
import com.example.documentsummary.ai.anthropic.model.AnthropicMessagesRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiTaskType;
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

class AnthropicRequestMapperTest {

    private final AnthropicRequestMapper mapper = new AnthropicRequestMapper();

    @Test
    void mapsModelFromSelectedProfile() {
        AnthropicMessagesRequest request = mapper.toAnthropicRequest(summarizationRequest("source text"));

        assertThat(request.model()).isEqualTo("claude-3-5-sonnet");
    }

    @Test
    void mapsSystemInstructionToSystem() {
        AnthropicMessagesRequest request = mapper.toAnthropicRequest(summarizationRequest("source text"));

        assertThat(request.system()).isEqualTo("system instruction");
    }

    @Test
    void mapsUserInstructionAndSourceTextToUserMessageContent() {
        AnthropicMessagesRequest request = mapper.toAnthropicRequest(summarizationRequest("source text"));

        assertThat(request.messages()).hasSize(1);
        assertThat(request.messages().getFirst().role()).isEqualTo("user");
        assertThat(request.messages().getFirst().content()).isEqualTo("user instruction\n\nsource text");
    }

    @Test
    void mapsMaxOutputTokensFromSelectedProfile() {
        AnthropicMessagesRequest request = mapper.toAnthropicRequest(summarizationRequest("source text"));

        assertThat(request.maxTokens()).isEqualTo(2000);
    }

    @Test
    void createsExactlyOneUserMessage() {
        AnthropicMessagesRequest request = mapper.toAnthropicRequest(summarizationRequest("source text"));

        assertThat(request.messages()).hasSize(1);
        assertThat(request.messages().getFirst().role()).isEqualTo("user");
    }

    @Test
    void rejectsNullRequest() {
        assertThatThrownBy(() -> mapper.toAnthropicRequest(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("request must not be null");
    }

    private static AiSummarizationRequest summarizationRequest(String sourceText) {
        AiProfile profile = new AiProfile(
                "profile-1",
                AiSummaryMode.STANDARD,
                AiProvider.ANTHROPIC,
                "claude-3-5-sonnet",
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
