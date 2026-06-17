package com.example.documentsummary.ai.client;

import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.model.AiProvider;

public interface AiClient {

    boolean supports(AiProvider provider);

    AiSummarizationResponse summarize(AiSummarizationRequest request);
}
