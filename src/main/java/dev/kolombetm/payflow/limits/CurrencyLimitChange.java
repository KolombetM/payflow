package dev.kolombetm.payflow.limits;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

@Entity
@Immutable
@Table(name="currency_limit_changes")
public class CurrencyLimitChange {
    @Id
    private UUID id;
    private Currency currency;
    private BigDecimal oldDailyLimit;
    private BigDecimal oldPerTransactionLimit;
    private BigDecimal newDailyLimit;
    private BigDecimal newPerTransactionLimit;
    private UUID changedBy;
    private Instant changedAt;
    private String reason;

    protected CurrencyLimitChange(){}

    private CurrencyLimitChange(Currency currency, BigDecimal oldDailyLimit, BigDecimal oldPerTransactionLimit, BigDecimal newDailyLimit, BigDecimal newPerTransactionLimit, UUID changedBy, Instant changedAt, String reason){
        this.id = UUID.randomUUID();
        this.currency = currency;
        this.oldDailyLimit = oldDailyLimit;
        this.oldPerTransactionLimit = oldPerTransactionLimit;
        this.newDailyLimit = newDailyLimit;
        this.newPerTransactionLimit = newPerTransactionLimit;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
        this.reason = reason;
    }
    public static CurrencyLimitChange create(Currency currency, BigDecimal oldDailyLimit, BigDecimal oldPerTransactionLimit, BigDecimal newDailyLimit, BigDecimal newPerTransactionLimit, UUID changedBy, Instant changedAt, String reason) {
        return new CurrencyLimitChange(currency, oldDailyLimit, oldPerTransactionLimit, newDailyLimit, newPerTransactionLimit, changedBy, changedAt, reason);
    }

    public UUID getId() {
        return id;
    }

    public Currency getCurrency() {
        return currency;
    }

    public BigDecimal getOldDailyLimit() {
        return oldDailyLimit;
    }

    public BigDecimal getOldPerTransactionLimit() {
        return oldPerTransactionLimit;
    }

    public BigDecimal getNewDailyLimit() {
        return newDailyLimit;
    }

    public BigDecimal getNewPerTransactionLimit() {
        return newPerTransactionLimit;
    }

    public UUID getChangedBy() {
        return changedBy;
    }

    public Instant getChangedAt() {
        return changedAt;
    }

    public String getReason() {
        return reason;
    }
}
