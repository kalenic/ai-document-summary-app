package com.example.documentsummary.ai.gemini;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.gemini.model.GeminiContent;
import com.example.documentsummary.ai.gemini.model.GeminiGenerateContentRequest;
import com.example.documentsummary.ai.gemini.model.GeminiGenerationConfig;
import com.example.documentsummary.ai.prompt.AiPrompt;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class GeminiRequestMapper {

    public GeminiGenerateContentRequest toGeminiRequest(AiSummarizationRequest request) {
        AiSummarizationRequest nonNullRequest =
                Objects.requireNonNull(request, "request must not be null");

        AiPrompt prompt = nonNullRequest.prompt();

        String userContent = prompt.userInstruction()
                + "\n\n"
                + prompt.sourceText();

        return new GeminiGenerateContentRequest(
                GeminiContent.system(prompt.systemInstruction()),
                List.of(GeminiContent.user(userContent)),
                new GeminiGenerationConfig(nonNullRequest.processingPlan().profile().maxOutputTokens())
        );
    }
}
