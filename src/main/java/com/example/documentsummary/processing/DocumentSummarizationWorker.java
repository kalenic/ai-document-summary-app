package com.example.documentsummary.processing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class DocumentSummarizationWorker {

    private final SummarizationJobProcessor summarizationJobProcessor;
    private final ObjectMapper objectMapper;

    public DocumentSummarizationWorker(
            SummarizationJobProcessor summarizationJobProcessor,
            ObjectMapper objectMapper
    ) {
        this.summarizationJobProcessor = Objects.requireNonNull(
                summarizationJobProcessor,
                "summarizationJobProcessor must not be null"
        );
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @KafkaListener(
            topics = "${app.kafka.topics.document-summary-jobs}",
            groupId = "${app.kafka.consumer-groups.document-summary-workers}"
    )
    public void onMessage(String payload) {
        DocumentSummaryJobMessage message = parseMessage(payload);
        summarizationJobProcessor.process(message.jobId());
    }

    private DocumentSummaryJobMessage parseMessage(String payload) {
        try {
            return objectMapper.readValue(payload, DocumentSummaryJobMessage.class);
        } catch (JsonProcessingException e) {
            // Rethrow so the listener fails and the offset is not committed.
            throw new IllegalArgumentException("Invalid Kafka payload for document summary job message", e);
        }
    }
}
