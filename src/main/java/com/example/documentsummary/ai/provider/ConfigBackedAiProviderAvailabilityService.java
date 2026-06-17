package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.config.AiProperties;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

@Service
public class ConfigBackedAiProviderAvailabilityService implements AiProviderAvailabilityService {

    private final AiRuntimeMode runtimeMode;
    private final Set<AiProvider> availableProviders;

    public ConfigBackedAiProviderAvailabilityService(AiProperties aiProperties) {
        AiProperties nonNullProperties = Objects.requireNonNull(aiProperties, "aiProperties must not be null");

        boolean fakeEnabled = nonNullProperties.fake().enabled();
        Set<AiProvider> enabledRealProviders = enabledRealProviders(nonNullProperties.providers());

        if (fakeEnabled) {
            this.runtimeMode = AiRuntimeMode.FAKE;
            this.availableProviders = Collections.unmodifiableSet(EnumSet.allOf(AiProvider.class));
        } else {
            this.runtimeMode = AiRuntimeMode.REAL;
            this.availableProviders = Collections.unmodifiableSet(enabledRealProviders);
        }
    }

    @Override
    public AiRuntimeMode runtimeMode() {
        return runtimeMode;
    }

    @Override
    public boolean isProviderAvailable(AiProvider provider) {
        if (provider == null) {
            return false;
        }
        return availableProviders.contains(provider);
    }

    @Override
    public Set<AiProvider> availableProviders() {
        return availableProviders;
    }

    private Set<AiProvider> enabledRealProviders(AiProperties.Providers providers) {
        AiProperties.Providers nonNullProviders =
                Objects.requireNonNull(providers, "providers must not be null");

        EnumSet<AiProvider> enabledProviders = EnumSet.noneOf(AiProvider.class);

        if (nonNullProviders.openai() != null && nonNullProviders.openai().enabled()) {
            enabledProviders.add(AiProvider.OPENAI);
        }

        if (nonNullProviders.anthropic() != null && nonNullProviders.anthropic().enabled()) {
            enabledProviders.add(AiProvider.ANTHROPIC);
        }

        if (nonNullProviders.gemini() != null && nonNullProviders.gemini().enabled()) {
            enabledProviders.add(AiProvider.GOOGLE_GEMINI);
        }

        return enabledProviders;
    }
}
