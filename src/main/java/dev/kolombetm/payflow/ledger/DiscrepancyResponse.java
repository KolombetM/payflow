package dev.kolombetm.payflow.ledger;

public record DiscrepancyResponse(
        DiscrepancyType type,
        String reference
) {
    public static DiscrepancyResponse from(Discrepancy discrepancy) {
        return new DiscrepancyResponse(discrepancy.type(), discrepancy.reference());
    }
}
