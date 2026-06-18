package com.example.documentsummary.outbox.maintenance;

import com.example.documentsummary.config.OutboxProperties;
import com.example.documentsummary.outbox.OutboxEventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class OutboxMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxMaintenanceScheduler.class);

    private final OutboxEventService outboxEventService;
    private final OutboxProperties outboxProperties;

    public OutboxMaintenanceScheduler(
            OutboxEventService outboxEventService,
            OutboxProperties outboxProperties
    ) {
        this.outboxEventService = Objects.requireNonNull(outboxEventService, "outboxEventService must not be null");
        this.outboxProperties = Objects.requireNonNull(outboxProperties, "outboxProperties must not be null");
    }

    @Scheduled(fixedDelayString = "${app.outbox.stale-publishing-recovery.interval}")
    public void recoverStalePublishingEvents() {
        if (!outboxProperties.stalePublishingRecovery().enabled()) {
            return;
        }

        int recovered = outboxEventService.recoverStalePublishingEvents();
        if (recovered > 0) {
            log.info("Recovered {} stale PUBLISHING outbox event(s)", recovered);
        }
    }

    @Scheduled(fixedDelayString = "${app.outbox.cleanup.interval}")
    public void cleanupOldTerminalEvents() {
        if (!outboxProperties.cleanup().enabled()) {
            return;
        }

        int deleted = outboxEventService.cleanupOldTerminalEvents();
        if (deleted > 0) {
            log.info("Deleted {} old terminal outbox event(s)", deleted);
        }
    }
}
