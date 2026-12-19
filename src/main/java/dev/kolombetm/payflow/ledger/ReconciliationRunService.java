package dev.kolombetm.payflow.ledger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class ReconciliationRunService {
    private static final Logger log = LoggerFactory.getLogger(ReconciliationRunService.class);

    private final ReconciliationService reconciliationService;
    private final ReconciliationRunRepository runRepository;
    private final Clock clock;

    public ReconciliationRunService(ReconciliationService reconciliationService, ReconciliationRunRepository runRepository, Clock clock) {
        this.reconciliationService = reconciliationService;
        this.runRepository = runRepository;
        this.clock = clock;
    }

    public ReconciliationRun runScheduled() {
        return run(ReconciliationTrigger.SCHEDULED, null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public ReconciliationRun runManual(UUID adminId) {
        return run(ReconciliationTrigger.MANUAL, adminId);
    }

    private ReconciliationRun run(ReconciliationTrigger trigger, UUID triggeredBy) {
        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        ReconciliationReport report = reconciliationService.check();
        Instant finishedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);

        ReconciliationRun saved = runRepository.save(
                ReconciliationRun.from(report, trigger, triggeredBy, startedAt, finishedAt)
        );

        if (saved.isConsistent()) {
            log.info("Reconciliation run {} ({}): consistent", saved.getId(), trigger);
        } else {
            log.error("Reconciliation run {} ({}): {} discrepancies found",
                    saved.getId(), trigger, saved.getDiscrepancies().size());
        }
        return saved;
    }
}
