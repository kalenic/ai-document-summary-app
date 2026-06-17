package com.example.documentsummary;

import com.example.documentsummary.config.AiProperties;
import com.example.documentsummary.config.MaintenanceProperties;
import com.example.documentsummary.config.KafkaConfig;
import com.example.documentsummary.config.OutboxProperties;
import com.example.documentsummary.config.StorageProperties;
import com.example.documentsummary.config.ProcessingLimitProperties;
import com.example.documentsummary.config.MinimumContentProperties;
import com.example.documentsummary.config.ChunkingProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({
        MaintenanceProperties.class,
        KafkaConfig.class,
        OutboxProperties.class,
        StorageProperties.class,
        ProcessingLimitProperties.class,
        MinimumContentProperties.class,
        ChunkingProperties.class,
        AiProperties.class
})
public class DocumentSummaryApplication {
    public static void main(String[] args) {
        SpringApplication.run(DocumentSummaryApplication.class, args);
    }
}

