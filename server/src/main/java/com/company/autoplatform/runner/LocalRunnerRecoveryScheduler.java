package com.company.autoplatform.runner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class LocalRunnerRecoveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(LocalRunnerRecoveryScheduler.class);

    private final LocalRunnerService localRunnerService;
    private final Duration offlineThreshold;

    public LocalRunnerRecoveryScheduler(
            LocalRunnerService localRunnerService,
            @Value("${app.local-runner.offline-threshold-seconds:120}") long offlineThresholdSeconds
    ) {
        this.localRunnerService = localRunnerService;
        this.offlineThreshold = Duration.ofSeconds(Math.max(30, Math.min(offlineThresholdSeconds, 3600)));
    }

    @Scheduled(fixedDelayString = "${app.local-runner.recovery-scan-delay-ms:30000}")
    public void runRecoveryScan() {
        int offlineTasks = 0;
        int timedOutTasks = 0;
        try {
            offlineTasks = localRunnerService.markOfflineRunners(offlineThreshold);
        } catch (RuntimeException exception) {
            log.error("Local Runner offline recovery scan failed", exception);
        }
        try {
            timedOutTasks = localRunnerService.markTimedOutTasks();
        } catch (RuntimeException exception) {
            log.error("Local Runner timeout recovery scan failed", exception);
        }
        if (offlineTasks > 0 || timedOutTasks > 0) {
            log.info("Local Runner recovery scan completed. offlineTasks={}, timedOutTasks={}", offlineTasks, timedOutTasks);
        }
    }
}
