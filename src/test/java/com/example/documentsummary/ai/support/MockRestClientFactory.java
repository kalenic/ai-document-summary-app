package com.example.documentsummary.ai.support;

import com.example.documentsummary.ai.http.RestClientFactory;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

/**
 * Test factory that preserves {@link org.springframework.test.web.client.MockRestServiceServer}
 * bindings by not replacing the request factory with a real HTTP client.
 */
public final class MockRestClientFactory extends RestClientFactory {

    @Override
    public RestClient create(
            RestClient.Builder builder,
            URI baseUrl,
            Duration timeout,
            Map<String, String> defaultHeaders
    ) {
        RestClient.Builder configuredBuilder = builder.baseUrl(baseUrl.toString());
        defaultHeaders.forEach(configuredBuilder::defaultHeader);
        return configuredBuilder.build();
    }
}
