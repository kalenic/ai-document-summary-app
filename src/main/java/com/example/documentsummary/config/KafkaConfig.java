package com.example.documentsummary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.kafka")
public record KafkaConfig(
        Topics topics,
        ConsumerGroups consumerGroups
) {
    public record Topics(
            String documentSummaryJobs
    ) {
    }

    public record ConsumerGroups(
            String documentSummaryWorkers
    ) {
    }
}

