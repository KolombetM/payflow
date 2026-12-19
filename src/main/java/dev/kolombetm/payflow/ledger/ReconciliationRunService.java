package dev.kolombetm.payflow.ledger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class ReconciliationRunService {
    private static final Logger log = LoggerFactory.getLogger(ReconciliationRunService.class);

    private final ReconciliationService reconciliationService;
    private final ReconciliationRunRepository reconciliationRunRepository;
    private final Clock clock;

    public ReconciliationRunService(ReconciliationService reconciliationService, ReconciliationRunRepository runRepository, Clock clock) {
        this.reconciliationService = reconciliationService;
        this.reconciliationRunRepository = runRepository;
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

        ReconciliationRun saved = reconciliationRunRepository.save(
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

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<ReconciliationRun> findRuns(Pageable pageable) {
        Pageable stable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                pageable.getSort().and(Sort.by(Sort.Direction.DESC, "id")));

        return reconciliationRunRepository.findAll(stable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ReconciliationRun getRun(UUID id) {
        return reconciliationRunRepository.findById(id).orElseThrow(() -> new ReconciliationRunNotFoundException(id));
    }
}
