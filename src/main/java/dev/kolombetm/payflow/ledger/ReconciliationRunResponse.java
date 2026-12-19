package dev.kolombetm.payflow.ledger;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationRunResponse(
        UUID id,
        ReconciliationTrigger trigger,
        UUID triggeredBy,
        Instant startedAt,
        Instant finishedAt,
        boolean consistent,
        List<DiscrepancyResponse> discrepancies
) {
    public static ReconciliationRunResponse from(ReconciliationRun run) {
        return new ReconciliationRunResponse(
                run.getId(),
                run.getTrigger(),
                run.getTriggeredBy(),
                run.getStartedAt(),
                run.getFinishedAt(),
                run.isConsistent(),
                run.getDiscrepancies().stream()
                        .map(DiscrepancyResponse::from)
                        .toList());
    }
}
