package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.ledger.ReconciliationRunService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReconciliationJob {
    private final ReconciliationRunService runService;

    public ReconciliationJob(ReconciliationRunService runService) {
        this.runService = runService;
    }

    @Scheduled(cron = "${payflow.reconciliation.cron}", zone = "UTC")
    void run() {
        runService.runScheduled();
    }
}
