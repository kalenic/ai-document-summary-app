package com.example.documentsummary.ai.client;

import com.example.documentsummary.ai.model.AiProvider;

public interface AiClientRouter {
    AiClient clientFor(AiProvider provider);
}
