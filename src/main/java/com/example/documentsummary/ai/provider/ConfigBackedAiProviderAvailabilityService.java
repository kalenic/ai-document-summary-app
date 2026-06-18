package com.example.documentsummary.ai.provider;

import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.config.AiProperties;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

@Service
public class ConfigBackedAiProviderAvailabilityService implements AiProviderAvailabilityService {

    private final AiRuntimeMode runtimeMode;
    private final Set<AiProvider> availableProviders;

    public ConfigBackedAiProviderAvailabilityService(AiProperties aiProperties) {
        boolean fakeEnabled = aiProperties.fake().enabled();
        Set<AiProvider> enabledRealProviders = enabledRealProviders(aiProperties.providers());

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
        EnumSet<AiProvider> enabledProviders = EnumSet.noneOf(AiProvider.class);

        if (providers.openai() != null && providers.openai().enabled()) {
            enabledProviders.add(AiProvider.OPENAI);
        }

        if (providers.anthropic() != null && providers.anthropic().enabled()) {
            enabledProviders.add(AiProvider.ANTHROPIC);
        }

        if (providers.gemini() != null && providers.gemini().enabled()) {
            enabledProviders.add(AiProvider.GOOGLE_GEMINI);
        }

        return enabledProviders;
    }
}
