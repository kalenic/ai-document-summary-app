package com.example.documentsummary.ai.openai;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesRequest;
import com.example.documentsummary.ai.prompt.AiPrompt;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class OpenAiRequestMapper {

    public OpenAiResponsesRequest toOpenAiRequest(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        AiPrompt prompt = nonNullRequest.prompt();

        String input = prompt.userInstruction()
                + "\n\n"
                + prompt.sourceText();

        return new OpenAiResponsesRequest(
                nonNullRequest.processingPlan().profile().model(),
                prompt.systemInstruction(),
                input,
                nonNullRequest.processingPlan().profile().maxOutputTokens()
        );
    }
}
