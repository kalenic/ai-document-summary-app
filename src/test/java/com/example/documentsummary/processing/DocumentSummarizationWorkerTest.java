package com.example.documentsummary.processing;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DocumentSummarizationWorkerTest {

    @Mock
    private SummarizationJobProcessor summarizationJobProcessor;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void parsesJsonPayloadAndDelegatesToProcessor() {
        DocumentSummarizationWorker worker = new DocumentSummarizationWorker(
                summarizationJobProcessor,
                objectMapper
        );
        UUID jobId = UUID.randomUUID();

        worker.onMessage("{\"jobId\":\"" + jobId + "\"}");

        verify(summarizationJobProcessor).process(jobId);
    }

    @Test
    void invalidJsonThrowsAndDoesNotAck() {
        DocumentSummarizationWorker worker = new DocumentSummarizationWorker(
                summarizationJobProcessor,
                objectMapper
        );

        assertThatThrownBy(() -> worker.onMessage("not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid Kafka payload");
    }
}

