package com.example.documentsummary.ai.client;

import com.example.documentsummary.ai.exception.AiClientUnavailableException;
import com.example.documentsummary.ai.exception.AiProviderFailureReason;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultAiClientRouterTest {

    @Test
    void returnsFirstClientThatSupportsProvider() {
        AiClient first = new StubClient(AiProvider.OPENAI, false);
        AiClient second = new StubClient(AiProvider.OPENAI, true);
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of(first, second));

        assertThat(router.clientFor(AiProvider.OPENAI)).isSameAs(second);
    }

    @Test
    void throwsAiClientUnavailableWhenNoClientSupportsProvider() {
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of(new StubClient(AiProvider.OPENAI, false)));

        assertThatThrownBy(() -> router.clientFor(AiProvider.ANTHROPIC))
                .isInstanceOfSatisfying(AiClientUnavailableException.class, ex -> {
                    assertThat(ex).hasMessage("No AI client available for provider ANTHROPIC");
                    assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.CLIENT_NOT_CONFIGURED);
                    assertThat(ex.provider()).isEqualTo(AiProvider.ANTHROPIC);
                });
    }

    @Test
    void emptyClientListThrowsAiClientUnavailable() {
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of());

        assertThatThrownBy(() -> router.clientFor(AiProvider.OPENAI))
                .isInstanceOfSatisfying(AiClientUnavailableException.class, ex ->
                        assertThat(ex.reason()).isEqualTo(AiProviderFailureReason.CLIENT_NOT_CONFIGURED));
    }

    @Test
    void rejectsNullProvider() {
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of());

        assertThatThrownBy(() -> router.clientFor(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("provider must not be null");
    }

    @Test
    void openAiClientIsSelectedForOpenAiWhenFakeDisabledAndOpenAiClientAvailable() {
        AiClient openAiClient = new StubClient(AiProvider.OPENAI, true);
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of(openAiClient));

        assertThat(router.clientFor(AiProvider.OPENAI)).isSameAs(openAiClient);
    }

    @Test
    void anthropicClientIsSelectedForAnthropicWhenFakeDisabledAndAnthropicClientAvailable() {
        AiClient anthropicClient = new StubClient(AiProvider.ANTHROPIC, true);
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of(anthropicClient));

        assertThat(router.clientFor(AiProvider.ANTHROPIC)).isSameAs(anthropicClient);
    }

    @Test
    void geminiClientIsSelectedForGoogleGeminiWhenFakeDisabledAndGeminiClientAvailable() {
        AiClient geminiClient = new StubClient(AiProvider.GOOGLE_GEMINI, true);
        DefaultAiClientRouter router = new DefaultAiClientRouter(List.of(geminiClient));

        assertThat(router.clientFor(AiProvider.GOOGLE_GEMINI)).isSameAs(geminiClient);
    }

    private static final class StubClient implements AiClient {
        private final AiProvider provider;
        private final boolean supports;

        private StubClient(AiProvider provider, boolean supports) {
            this.provider = provider;
            this.supports = supports;
        }

        @Override
        public boolean supports(AiProvider provider) {
            return this.supports && this.provider == provider;
        }

        @Override
        public AiSummarizationResponse summarize(AiSummarizationRequest request) {
            throw new UnsupportedOperationException();
        }
    }
}
