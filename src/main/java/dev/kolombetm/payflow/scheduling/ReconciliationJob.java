package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.ledger.ReconciliationRunService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReconciliationJob {
    private final ReconciliationRunService runService;

    public ReconciliationJob(ReconciliationRunService runService) {
        this.runService = runService;
    }

    @SchedulerLock(name = "ReconciliationJob", lockAtMostFor = "500s", lockAtLeastFor = "10s")
    @Scheduled(cron = "${payflow.reconciliation.cron}", zone = "UTC")
    void run() {
        runService.runScheduled();
    }
}
