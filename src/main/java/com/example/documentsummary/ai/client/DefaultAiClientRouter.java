package com.example.documentsummary.ai.client;

import com.example.documentsummary.ai.exception.AiProviderExceptionSupport;
import com.example.documentsummary.ai.model.AiProvider;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DefaultAiClientRouter implements AiClientRouter {

    private final List<AiClient> clients;

    public DefaultAiClientRouter(List<AiClient> clients) {
        this.clients = List.copyOf(clients);
    }

    @Override
    public AiClient clientFor(AiProvider provider) {
        if (provider == null) {
            throw new IllegalArgumentException("provider must not be null");
        }

        return clients.stream()
                .filter(client -> client.supports(provider))
                .findFirst()
                .orElseThrow(() -> AiProviderExceptionSupport.clientNotConfigured(provider));
    }
}
