package com.example.documentsummary.outbox;

import com.example.documentsummary.common.WorkerIdentityProvider;
import com.example.documentsummary.config.KafkaConfig;
import com.example.documentsummary.config.OutboxProperties;
import com.example.documentsummary.outbox.view.OutboxEventToPublish;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxKafkaPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxKafkaPublisher.class);

    private final OutboxEventService outboxEventService;
    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final KafkaConfig kafkaConfig;
    private final OutboxProperties outboxProperties;
    private final WorkerIdentityProvider workerIdentityProvider;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxKafkaPublisher(
            OutboxEventService outboxEventService,
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            KafkaConfig kafkaConfig,
            OutboxProperties outboxProperties,
            WorkerIdentityProvider workerIdentityProvider,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.outboxEventService = outboxEventService;
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.kafkaConfig = kafkaConfig;
        this.outboxProperties = outboxProperties;
        this.workerIdentityProvider = workerIdentityProvider;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.outbox.publisher.poll-interval}")
    public void publishDueEvents() {
        String publisherOwner = workerIdentityProvider.workerId();
        int batchSize = outboxProperties.publisher().batchSize();

        List<OutboxEventToPublish> events = outboxEventService.claimDuePendingEvents(publisherOwner, batchSize);
        if (events.isEmpty()) {
            return;
        }

        for (OutboxEventToPublish event : events) {
            publishSingleEvent(event, publisherOwner);
        }
    }

    private void publishSingleEvent(OutboxEventToPublish event, String publisherOwner) {
        UUID eventId = Objects.requireNonNull(event.id(), "eventId must not be null");
        String nonNullPublisherOwner = Objects.requireNonNull(publisherOwner, "publisherOwner must not be null");

        try {
            UUID jobId = extractJobId(event.payloadJson());
            String topic = kafkaConfig.topics().documentSummaryJobs();
            String payload = objectMapper.writeValueAsString(java.util.Map.of("jobId", jobId.toString()));

            ProducerRecord<String, String> record = new ProducerRecord<>(topic, jobId.toString(), payload);
            record.headers().add(new RecordHeader(
                    "eventId",
                    eventId.toString().getBytes(StandardCharsets.UTF_8)
            ));
            record.headers().add(new RecordHeader(
                    "eventType",
                    event.eventType().name().getBytes(StandardCharsets.UTF_8)
            ));

            kafkaTemplate.send(record).get();

            outboxEventService.markPublished(eventId, nonNullPublisherOwner);
        } catch (Exception ex) {
            log.warn("Failed to publish outbox event {}", eventId, ex);
            handlePublishFailure(eventId, nonNullPublisherOwner, ex);
        }
    }

    private UUID extractJobId(String payloadJson) throws java.io.IOException {
        JsonNode node = objectMapper.readTree(payloadJson);
        return UUID.fromString(node.get("jobId").asText());
    }

    private void handlePublishFailure(UUID eventId, String publisherOwner, Exception ex) {
        UUID nonNullEventId = Objects.requireNonNull(eventId, "eventId must not be null");
        String nonNullPublisherOwner = Objects.requireNonNull(publisherOwner, "publisherOwner must not be null");

        String safeError = truncate(ex.getMessage() != null ? ex.getMessage() : "Kafka publish failed", 1000);

        var event = outboxEventRepository.findById(nonNullEventId).orElse(null);
        if (event == null) {
            return;
        }

        if (event.getPublishAttemptCount() >= event.getMaxPublishAttempts()) {
            outboxEventService.markPublishFailed(nonNullEventId, nonNullPublisherOwner, safeError);
            return;
        }

        Duration backoff = Duration.ofSeconds(Math.min(30, event.getPublishAttemptCount() * 5L));
        Instant nextAttemptAt = clock.instant().plus(backoff);
        outboxEventService.markPendingForRetry(nonNullEventId, nonNullPublisherOwner, nextAttemptAt, safeError);
    }

    private static String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
