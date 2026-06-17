package com.example.documentsummary.job;

import com.example.documentsummary.common.SafeErrorMessageResolver;
import com.example.documentsummary.config.MaintenanceProperties;
import com.example.documentsummary.job.view.StorageCleanupJobView;
import com.example.documentsummary.outbox.summary.SummaryJobEventRecorder;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultSummaryJobServiceTest {

    @Mock
    private SummaryJobRepository summaryJobRepository;

    @Mock
    private SummaryJobEventRecorder summaryJobEventRecorder;

    @Mock
    private SafeErrorMessageResolver safeErrorMessageResolver;

    @Mock
    private TemporaryFileStorage temporaryFileStorage;

    private final Clock clock = Clock.fixed(TestClockConfig.FIXED_INSTANT, ZoneOffset.UTC);

    private DefaultSummaryJobService service;

    @BeforeEach
    void setUp() {
        service = new DefaultSummaryJobService(
                summaryJobRepository,
                summaryJobEventRecorder,
                maintenanceProperties(100),
                safeErrorMessageResolver,
                temporaryFileStorage,
                clock
        );
    }

    @Test
    void markStorageDeletedSetsStorageDeletedAt() {
        UUID jobId = UUID.randomUUID();

        service.markStorageDeleted(jobId);

        Instant now = TestClockConfig.FIXED_INSTANT;
        verify(summaryJobRepository).markStorageDeleted(jobId, now, now);
    }

    @Test
    void cleanupTerminalJobStorageDeletesStorageAndMarksDeleted() {
        UUID jobId = UUID.randomUUID();
        StorageCleanupJobView job = new StorageCleanupJobView(jobId, "local", "summary-jobs/" + jobId + "/input");
        when(summaryJobRepository.findTerminalJobsWithUndeletedStorage(any(Pageable.class)))
                .thenReturn(List.of(job));
        when(summaryJobRepository.markStorageDeleted(eq(jobId), any(Instant.class), any(Instant.class)))
                .thenReturn(1);

        int cleaned = service.cleanupTerminalJobStorage();

        assertThat(cleaned).isEqualTo(1);
        verify(temporaryFileStorage).delete("local", job.storageKey());
        verify(summaryJobRepository).markStorageDeleted(jobId, TestClockConfig.FIXED_INSTANT, TestClockConfig.FIXED_INSTANT);
    }

    @Test
    void cleanupTerminalJobStorageDoesNotMarkDeletedWhenStorageDeleteFails() {
        UUID jobId = UUID.randomUUID();
        StorageCleanupJobView job = new StorageCleanupJobView(jobId, "local", "summary-jobs/" + jobId + "/input");
        when(summaryJobRepository.findTerminalJobsWithUndeletedStorage(any(Pageable.class)))
                .thenReturn(List.of(job));
        doThrow(new RuntimeException("delete failed"))
                .when(temporaryFileStorage).delete("local", job.storageKey());

        assertThatThrownBy(() -> service.cleanupTerminalJobStorage())
                .isInstanceOf(RuntimeException.class)
                .hasMessage("delete failed");

        verify(summaryJobRepository, never()).markStorageDeleted(any(), any(), any());
    }

    @Test
    void cleanupTerminalJobStorageUsesBatchSize() {
        when(summaryJobRepository.findTerminalJobsWithUndeletedStorage(any(Pageable.class)))
                .thenReturn(List.of());

        service.cleanupTerminalJobStorage();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(summaryJobRepository).findTerminalJobsWithUndeletedStorage(pageableCaptor.capture());
        assertThat(pageableCaptor.getValue()).isEqualTo(PageRequest.of(0, 100));
    }

    @Test
    void cleanupTerminalJobStorageDoesNotCountWhenMarkStorageDeletedReturnsZero() {
        UUID jobId = UUID.randomUUID();
        StorageCleanupJobView job = new StorageCleanupJobView(jobId, "local", "summary-jobs/" + jobId + "/input");
        when(summaryJobRepository.findTerminalJobsWithUndeletedStorage(any(Pageable.class)))
                .thenReturn(List.of(job));
        when(summaryJobRepository.markStorageDeleted(eq(jobId), any(Instant.class), any(Instant.class)))
                .thenReturn(0);

        int cleaned = service.cleanupTerminalJobStorage();

        assertThat(cleaned).isZero();
        verify(temporaryFileStorage).delete("local", job.storageKey());
    }

    private static MaintenanceProperties maintenanceProperties(int storageBatchSize) {
        return new MaintenanceProperties(
                3,
                Duration.ofMinutes(30),
                Duration.ofHours(24),
                Duration.ofHours(24),
                new MaintenanceProperties.StaleProcessingRecovery(true, Duration.ofMinutes(1), 50, Duration.ofSeconds(30)),
                new MaintenanceProperties.ExpiredResultCleanup(true, Duration.ofMinutes(10), 100),
                new MaintenanceProperties.StorageCleanup(true, Duration.ofMinutes(5), storageBatchSize)
        );
    }
}
