package com.example.documentsummary.ai.anthropic;

import com.example.documentsummary.ai.anthropic.model.AnthropicMessage;
import com.example.documentsummary.ai.anthropic.model.AnthropicMessagesRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.prompt.AiPrompt;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class AnthropicRequestMapper {

    public AnthropicMessagesRequest toAnthropicRequest(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        AiPrompt prompt = nonNullRequest.prompt();

        String userContent = prompt.userInstruction()
                + "\n\n"
                + prompt.sourceText();

        return new AnthropicMessagesRequest(
                nonNullRequest.processingPlan().profile().model(),
                nonNullRequest.processingPlan().profile().maxOutputTokens(),
                prompt.systemInstruction(),
                List.of(AnthropicMessage.user(userContent))
        );
    }
}
