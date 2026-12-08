package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.ledger.ReconciliationReport;
import dev.kolombetm.payflow.ledger.ReconciliationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class AdminController {
    private final ReconciliationService reconciliationService;

    public AdminController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/reconciliation")
    public ReconciliationReport getReport() {
        return this.reconciliationService.check();
    }
}
