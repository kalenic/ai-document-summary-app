package com.example.documentsummary.ai.client;

import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.model.AiProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class DefaultAiClientRouter implements AiClientRouter {

    private final List<AiClient> clients;

    public DefaultAiClientRouter(List<AiClient> clients) {
        this.clients = List.copyOf(Objects.requireNonNull(clients, "clients must not be null"));
    }

    @Override
    public AiClient clientFor(AiProvider provider) {
        AiProvider nonNullProvider = Objects.requireNonNull(provider, "provider must not be null");

        return clients.stream()
                .filter(client -> client.supports(nonNullProvider))
                .findFirst()
                .orElseThrow(() -> new AiClientUnavailableException(
                        "No AI client available for provider " + nonNullProvider
                ));
    }
}
