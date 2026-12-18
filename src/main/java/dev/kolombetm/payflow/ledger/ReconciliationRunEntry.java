package dev.kolombetm.payflow.ledger;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "reconciliation_runs")
public class ReconciliationRunEntry {
    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    private ReconciliationTrigger trigger;

    private UUID triggeredBy;
    private Instant startedAt;
    private Instant finishedAt;
    private boolean consistent;

    @ElementCollection
    @CollectionTable(name = "reconciliation_discrepancies",
            joinColumns = @JoinColumn(name = "run_id"))
    private List<Discrepancy> discrepancies = new ArrayList<>();

    protected ReconciliationRunEntry() { }

    private ReconciliationRunEntry(ReconciliationTrigger trigger, UUID triggeredBy,
                                   Instant startedAt, Instant finishedAt,
                                   List<Discrepancy> discrepancies) {
        this.id = UUID.randomUUID();
        this.trigger = trigger;
        this.triggeredBy = triggeredBy;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.discrepancies = new ArrayList<>(discrepancies);
        this.consistent = discrepancies.isEmpty();
    }

    static ReconciliationRunEntry from(ReconciliationReport report, ReconciliationTrigger trigger,
                                       UUID triggeredBy, Instant startedAt, Instant finishedAt) {
        List<Discrepancy> discrepancies = new ArrayList<>();
        report.unbalancedCurrencies().forEach(code ->
                discrepancies.add(new Discrepancy(DiscrepancyType.UNBALANCED_CURRENCY, code)));
        report.mismatchedAccounts().forEach(id ->
                discrepancies.add(new Discrepancy(DiscrepancyType.BALANCE_MISMATCH, id.toString())));
        report.paymentsWithoutEntries().forEach(id ->
                discrepancies.add(new Discrepancy(DiscrepancyType.PAYMENT_WITHOUT_ENTRIES, id.toString())));

        return new ReconciliationRunEntry(trigger, triggeredBy, startedAt, finishedAt, discrepancies);
    }

    public List<Discrepancy> getDiscrepancies() {
        return List.copyOf(discrepancies);
    }

    public UUID getId() {
        return id;
    }

    public ReconciliationTrigger getTrigger() {
        return trigger;
    }

    public UUID getTriggeredBy() {
        return triggeredBy;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public boolean isConsistent() {
        return consistent;
    }
}
