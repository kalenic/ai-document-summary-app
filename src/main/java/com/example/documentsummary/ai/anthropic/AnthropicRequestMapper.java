package com.example.documentsummary.ai.anthropic;

import com.example.documentsummary.ai.anthropic.model.AnthropicMessage;
import com.example.documentsummary.ai.anthropic.model.AnthropicMessagesRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.prompt.AiPrompt;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AnthropicRequestMapper {

    public AnthropicMessagesRequest toAnthropicRequest(AiSummarizationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request must not be null");
        }

        AiPrompt prompt = request.prompt();

        String userContent = prompt.userInstruction()
                + "\n\n"
                + prompt.sourceText();

        return new AnthropicMessagesRequest(
                request.processingPlan().profile().model(),
                request.processingPlan().profile().maxOutputTokens(),
                prompt.systemInstruction(),
                List.of(AnthropicMessage.user(userContent))
        );
    }
}
