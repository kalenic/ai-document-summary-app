package com.example.documentsummary.ai.http;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

@Component
public class RestClientFactory {

    public RestClient create(
            RestClient.Builder builder,
            URI baseUrl,
            Duration timeout,
            Map<String, String> defaultHeaders
    ) {
        RestClient.Builder nonNullBuilder = Objects.requireNonNull(builder, "builder must not be null");
        URI nonNullBaseUrl = Objects.requireNonNull(baseUrl, "baseUrl must not be null");
        Duration nonNullTimeout = Objects.requireNonNull(timeout, "timeout must not be null");
        Map<String, String> nonNullDefaultHeaders =
                Map.copyOf(Objects.requireNonNull(defaultHeaders, "defaultHeaders must not be null"));

        if (nonNullTimeout.isZero() || nonNullTimeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(nonNullTimeout);
        requestFactory.setReadTimeout(nonNullTimeout);

        RestClient.Builder configuredBuilder = nonNullBuilder
                .requestFactory(requestFactory)
                .baseUrl(nonNullBaseUrl.toString());

        nonNullDefaultHeaders.forEach(configuredBuilder::defaultHeader);

        return configuredBuilder.build();
    }
}
