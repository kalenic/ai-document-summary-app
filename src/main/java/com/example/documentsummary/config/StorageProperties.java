package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        Local local,
        Temporary temporary
) {
    public record Local(String rootDirectory) {
    }

    public record Temporary(Duration ttl) {
    }
}

