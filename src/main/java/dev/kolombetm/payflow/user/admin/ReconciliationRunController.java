package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.common.PageResponse;
import dev.kolombetm.payflow.ledger.ReconciliationRun;
import dev.kolombetm.payflow.ledger.ReconciliationRunResponse;
import dev.kolombetm.payflow.ledger.ReconciliationRunService;
import dev.kolombetm.payflow.ledger.ReconciliationRunSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/admin/reconciliation-runs")
public class ReconciliationRunController {

    private final ReconciliationRunService reconciliationRunService;

    public ReconciliationRunController(ReconciliationRunService reconciliationRunService) {
        this.reconciliationRunService = reconciliationRunService;
    }

    @PostMapping
    public ResponseEntity<ReconciliationRunResponse> run(@AuthenticationPrincipal Jwt jwt) {
        ReconciliationRun run = reconciliationRunService.runManual(UUID.fromString(jwt.getSubject()));
        return ResponseEntity
                .created(URI.create("/admin/reconciliation-runs/" + run.getId()))
                .body(ReconciliationRunResponse.from(run));
    }

    @GetMapping
    public PageResponse<ReconciliationRunSummaryResponse> getRuns(@PageableDefault(size = 20, sort = "startedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<ReconciliationRun> reconciliationRuns = reconciliationRunService.findRuns(pageable);
        return PageResponse.from(reconciliationRuns.map(ReconciliationRunSummaryResponse::from));
    }

    @GetMapping("/{id}")
    public ReconciliationRunResponse getRun(@PathVariable UUID id) {
        return ReconciliationRunResponse.from(reconciliationRunService.getRun(id));
    }
}
