package dev.kolombetm.payflow.ledger;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public record Discrepancy(
        @Enumerated(EnumType.STRING)
        DiscrepancyType type,
        String reference
) {
}
