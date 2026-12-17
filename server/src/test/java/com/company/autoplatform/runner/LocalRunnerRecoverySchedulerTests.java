package com.company.autoplatform.runner;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class LocalRunnerRecoverySchedulerTests {

    @Test
    void scansOfflineAndTimedOutTasksWithConfiguredThreshold() {
        LocalRunnerService service = mock(LocalRunnerService.class);
        LocalRunnerRecoveryScheduler scheduler = new LocalRunnerRecoveryScheduler(service, 90);

        scheduler.runRecoveryScan();

        verify(service).markOfflineRunners(eq(Duration.ofSeconds(90)));
        verify(service).markTimedOutTasks();
    }

    @Test
    void keepsTheRecoveryScanAliveWhenOneScanFails() {
        LocalRunnerService service = mock(LocalRunnerService.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("database unavailable"))
                .when(service).markOfflineRunners(eq(Duration.ofSeconds(120)));
        LocalRunnerRecoveryScheduler scheduler = new LocalRunnerRecoveryScheduler(service, 120);

        scheduler.runRecoveryScan();

        verify(service).markTimedOutTasks();
    }
}
