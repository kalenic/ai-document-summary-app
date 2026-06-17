package com.example.documentsummary.ai.prompt;

public interface AiPromptFactory {
    AiPrompt createPrompt(AiPromptRequest request);
}
