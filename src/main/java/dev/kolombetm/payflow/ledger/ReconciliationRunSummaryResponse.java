package dev.kolombetm.payflow.ledger;

import java.time.Instant;
import java.util.UUID;

public record ReconciliationRunSummaryResponse(
        UUID id,
        ReconciliationTrigger trigger,
        UUID triggeredBy,
        Instant startedAt,
        Instant finishedAt,
        boolean consistent
) {
    public static ReconciliationRunSummaryResponse from(ReconciliationRun reconciliationRun) {
        return new ReconciliationRunSummaryResponse(reconciliationRun.getId(), reconciliationRun.getTrigger(),
                reconciliationRun.getTriggeredBy(), reconciliationRun.getStartedAt(), reconciliationRun.getFinishedAt(), reconciliationRun.isConsistent());
    }
}
