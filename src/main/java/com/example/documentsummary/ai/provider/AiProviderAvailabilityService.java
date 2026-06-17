package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.model.AiProvider;

import java.util.Set;

public interface AiProviderAvailabilityService {

    AiRuntimeMode runtimeMode();

    boolean isProviderAvailable(AiProvider provider);

    Set<AiProvider> availableProviders();
}
