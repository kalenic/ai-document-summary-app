package com.example.documentsummary.outbox.maintenance;

import com.example.documentsummary.config.OutboxProperties;
import com.example.documentsummary.outbox.OutboxEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxMaintenanceSchedulerTest {

    @Mock
    private OutboxEventService outboxEventService;

    private OutboxMaintenanceScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new OutboxMaintenanceScheduler(outboxEventService, allEnabledProperties());
    }

    @Test
    void recoverStalePublishingEventsDoesNothingWhenDisabled() {
        scheduler = new OutboxMaintenanceScheduler(
                outboxEventService,
                propertiesWithStaleRecoveryDisabled()
        );

        scheduler.recoverStalePublishingEvents();

        verify(outboxEventService, never()).recoverStalePublishingEvents();
    }

    @Test
    void recoverStalePublishingEventsCallsServiceWhenEnabled() {
        when(outboxEventService.recoverStalePublishingEvents()).thenReturn(2);

        scheduler.recoverStalePublishingEvents();

        verify(outboxEventService).recoverStalePublishingEvents();
    }

    @Test
    void cleanupOldTerminalEventsDoesNothingWhenDisabled() {
        scheduler = new OutboxMaintenanceScheduler(
                outboxEventService,
                propertiesWithCleanupDisabled()
        );

        scheduler.cleanupOldTerminalEvents();

        verify(outboxEventService, never()).cleanupOldTerminalEvents();
    }

    @Test
    void cleanupOldTerminalEventsCallsServiceWhenEnabled() {
        when(outboxEventService.cleanupOldTerminalEvents()).thenReturn(3);

        scheduler.cleanupOldTerminalEvents();

        verify(outboxEventService).cleanupOldTerminalEvents();
    }

    private static OutboxProperties allEnabledProperties() {
        return outboxProperties(true, true);
    }

    private static OutboxProperties propertiesWithStaleRecoveryDisabled() {
        return outboxProperties(false, true);
    }

    private static OutboxProperties propertiesWithCleanupDisabled() {
        return outboxProperties(true, false);
    }

    private static OutboxProperties outboxProperties(boolean staleRecoveryEnabled, boolean cleanupEnabled) {
        return new OutboxProperties(
                new OutboxProperties.Publisher(true, 10, Duration.ofSeconds(1), Duration.ofMinutes(2), 5),
                new OutboxProperties.StalePublishingRecovery(staleRecoveryEnabled, Duration.ofMinutes(1), 100),
                new OutboxProperties.Cleanup(
                        cleanupEnabled,
                        Duration.ofMinutes(10),
                        Duration.ofHours(72),
                        Duration.ofDays(7),
                        500
                )
        );
    }
}
