package dev.kolombetm.payflow.ledger;

import dev.kolombetm.payflow.common.NotFoundException;

import java.util.UUID;

public class ReconciliationRunNotFoundException extends NotFoundException {
    public ReconciliationRunNotFoundException(UUID id) {
        super("Reconciliation run with id " + id + " was not found");
    }
}
