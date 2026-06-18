package com.example.documentsummary.ai.openai;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.openai.model.OpenAiResponsesRequest;
import com.example.documentsummary.ai.prompt.AiPrompt;
import org.springframework.stereotype.Component;

@Component
public class OpenAiRequestMapper {

    public OpenAiResponsesRequest toOpenAiRequest(AiSummarizationRequest request) {
        AiPrompt prompt = request.prompt();

        String input = prompt.userInstruction()
                + "\n\n"
                + prompt.sourceText();

        return new OpenAiResponsesRequest(
                request.processingPlan().profile().model(),
                prompt.systemInstruction(),
                input,
                request.processingPlan().profile().maxOutputTokens()
        );
    }
}
