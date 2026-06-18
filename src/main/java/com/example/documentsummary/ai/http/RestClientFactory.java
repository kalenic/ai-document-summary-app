package com.example.documentsummary.ai.http;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

@Component
public class RestClientFactory {

    public RestClient create(
            RestClient.Builder builder,
            URI baseUrl,
            Duration timeout,
            Map<String, String> defaultHeaders
    ) {
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);

        RestClient.Builder configuredBuilder = builder
                .requestFactory(requestFactory)
                .baseUrl(baseUrl.toString());

        Map.copyOf(defaultHeaders).forEach(configuredBuilder::defaultHeader);

        return configuredBuilder.build();
    }
}
