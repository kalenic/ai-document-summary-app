package com.example.documentsummary.job.maintenance;

import com.example.documentsummary.config.MaintenanceProperties;
import com.example.documentsummary.job.SummaryJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SummaryJobMaintenanceSchedulerTest {

    @Mock
    private SummaryJobService summaryJobService;

    private SummaryJobMaintenanceScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new SummaryJobMaintenanceScheduler(summaryJobService, allEnabledProperties());
    }

    @Test
    void recoverStaleProcessingJobsDoesNothingWhenDisabled() {
        scheduler = new SummaryJobMaintenanceScheduler(
                summaryJobService,
                propertiesWithStaleRecoveryDisabled()
        );

        scheduler.recoverStaleProcessingJobs();

        verify(summaryJobService, never()).recoverStaleProcessingJobs();
    }

    @Test
    void recoverStaleProcessingJobsCallsServiceWhenEnabled() {
        when(summaryJobService.recoverStaleProcessingJobs()).thenReturn(2);

        scheduler.recoverStaleProcessingJobs();

        verify(summaryJobService).recoverStaleProcessingJobs();
    }

    @Test
    void expireOldResultsDoesNothingWhenDisabled() {
        scheduler = new SummaryJobMaintenanceScheduler(
                summaryJobService,
                propertiesWithExpiredCleanupDisabled()
        );

        scheduler.expireOldResults();

        verify(summaryJobService, never()).expireOldResults();
    }

    @Test
    void expireOldResultsCallsServiceWhenEnabled() {
        when(summaryJobService.expireOldResults()).thenReturn(3);

        scheduler.expireOldResults();

        verify(summaryJobService).expireOldResults();
    }

    @Test
    void cleanupTerminalJobStorageDoesNothingWhenDisabled() {
        scheduler = new SummaryJobMaintenanceScheduler(
                summaryJobService,
                propertiesWithStorageCleanupDisabled()
        );

        scheduler.cleanupTerminalJobStorage();

        verify(summaryJobService, never()).cleanupTerminalJobStorage();
    }

    @Test
    void cleanupTerminalJobStorageCallsServiceWhenEnabled() {
        when(summaryJobService.cleanupTerminalJobStorage()).thenReturn(1);

        scheduler.cleanupTerminalJobStorage();

        verify(summaryJobService).cleanupTerminalJobStorage();
    }

    @Test
    void cleanupTerminalJobStorageCatchesAndLogsServiceException() {
        doThrow(new RuntimeException("storage failed"))
                .when(summaryJobService).cleanupTerminalJobStorage();

        scheduler.cleanupTerminalJobStorage();

        verify(summaryJobService).cleanupTerminalJobStorage();
    }

    private static MaintenanceProperties allEnabledProperties() {
        return new MaintenanceProperties(
                3,
                Duration.ofMinutes(30),
                Duration.ofHours(24),
                Duration.ofHours(24),
                new MaintenanceProperties.StaleProcessingRecovery(true, Duration.ofMinutes(1), 50, Duration.ofSeconds(30)),
                new MaintenanceProperties.ExpiredResultCleanup(true, Duration.ofMinutes(10), 100),
                new MaintenanceProperties.StorageCleanup(true, Duration.ofMinutes(5), 100)
        );
    }

    private static MaintenanceProperties propertiesWithStaleRecoveryDisabled() {
        return new MaintenanceProperties(
                3,
                Duration.ofMinutes(30),
                Duration.ofHours(24),
                Duration.ofHours(24),
                new MaintenanceProperties.StaleProcessingRecovery(false, Duration.ofMinutes(1), 50, Duration.ofSeconds(30)),
                new MaintenanceProperties.ExpiredResultCleanup(true, Duration.ofMinutes(10), 100),
                new MaintenanceProperties.StorageCleanup(true, Duration.ofMinutes(5), 100)
        );
    }

    private static MaintenanceProperties propertiesWithExpiredCleanupDisabled() {
        return new MaintenanceProperties(
                3,
                Duration.ofMinutes(30),
                Duration.ofHours(24),
                Duration.ofHours(24),
                new MaintenanceProperties.StaleProcessingRecovery(true, Duration.ofMinutes(1), 50, Duration.ofSeconds(30)),
                new MaintenanceProperties.ExpiredResultCleanup(false, Duration.ofMinutes(10), 100),
                new MaintenanceProperties.StorageCleanup(true, Duration.ofMinutes(5), 100)
        );
    }

    private static MaintenanceProperties propertiesWithStorageCleanupDisabled() {
        return new MaintenanceProperties(
                3,
                Duration.ofMinutes(30),
                Duration.ofHours(24),
                Duration.ofHours(24),
                new MaintenanceProperties.StaleProcessingRecovery(true, Duration.ofMinutes(1), 50, Duration.ofSeconds(30)),
                new MaintenanceProperties.ExpiredResultCleanup(true, Duration.ofMinutes(10), 100),
                new MaintenanceProperties.StorageCleanup(false, Duration.ofMinutes(5), 100)
        );
    }
}
