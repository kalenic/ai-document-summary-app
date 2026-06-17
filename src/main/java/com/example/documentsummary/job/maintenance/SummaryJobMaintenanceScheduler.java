package com.example.documentsummary.job.maintenance;

import com.example.documentsummary.config.MaintenanceProperties;
import com.example.documentsummary.job.SummaryJobService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class SummaryJobMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(SummaryJobMaintenanceScheduler.class);

    private final SummaryJobService summaryJobService;
    private final MaintenanceProperties maintenanceProperties;

    public SummaryJobMaintenanceScheduler(
            SummaryJobService summaryJobService,
            MaintenanceProperties maintenanceProperties
    ) {
        this.summaryJobService = Objects.requireNonNull(summaryJobService, "summaryJobService must not be null");
        this.maintenanceProperties = Objects.requireNonNull(
                maintenanceProperties,
                "maintenanceProperties must not be null"
        );
    }

    @Scheduled(fixedDelayString = "${app.jobs.stale-processing-recovery.interval}")
    public void recoverStaleProcessingJobs() {
        if (!maintenanceProperties.staleProcessingRecovery().enabled()) {
            return;
        }

        int recovered = summaryJobService.recoverStaleProcessingJobs();
        if (recovered > 0) {
            log.info("Recovered {} stale PROCESSING summary job(s)", recovered);
        }
    }

    @Scheduled(fixedDelayString = "${app.jobs.expired-result-cleanup.interval}")
    public void expireOldResults() {
        if (!maintenanceProperties.expiredResultCleanup().enabled()) {
            return;
        }

        int expired = summaryJobService.expireOldResults();
        if (expired > 0) {
            log.info("Deleted {} expired terminal summary job(s)", expired);
        }
    }

    @Scheduled(fixedDelayString = "${app.jobs.storage-cleanup.interval}")
    public void cleanupTerminalJobStorage() {
        if (!maintenanceProperties.storageCleanup().enabled()) {
            return;
        }

        try {
            int cleaned = summaryJobService.cleanupTerminalJobStorage();
            if (cleaned > 0) {
                log.info("Deleted storage for {} terminal summary job(s)", cleaned);
            }
        } catch (Exception ex) {
            log.warn("Summary job storage cleanup failed", ex);
        }
    }
}
