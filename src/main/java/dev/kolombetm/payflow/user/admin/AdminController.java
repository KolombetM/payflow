package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.ledger.ReconciliationRun;
import dev.kolombetm.payflow.ledger.ReconciliationRunService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/admin")
public class AdminController {
    private final ReconciliationRunService reconciliationRunService;

    public AdminController(ReconciliationRunService reconciliationRunService) {
        this.reconciliationRunService = reconciliationRunService;
    }

    @GetMapping("/reconciliation")
    public ReconciliationRun getReport(@AuthenticationPrincipal Jwt jwt) {
        return this.reconciliationRunService.runManual(UUID.fromString(jwt.getSubject()));
    }
}
