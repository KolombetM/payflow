package dev.kolombetm.payflow.ledger;

import jakarta.persistence.Embeddable;

@Embeddable
public record Discrepancy(
        DiscrepancyType type,
        String reference
) {
}
