package dev.kolombetm.payflow.limits;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Currency;

@Entity
@Table(name="currency_limits")
public class CurrencyLimit {
    @Id
    private Currency code;
    private BigDecimal dailyLimit;
    private BigDecimal perTransactionLimit;
    protected CurrencyLimit(){}

    public CurrencyLimit(Currency code, BigDecimal dailyLimit, BigDecimal perTransactionLimit) {
        this.code = code;
        this.dailyLimit = dailyLimit;
        this.perTransactionLimit = perTransactionLimit;
    }

    public void change(BigDecimal newDailyLimit, BigDecimal newPerTransactionLimit) {
        if ( newPerTransactionLimit.compareTo(newDailyLimit) > 0 ) {
            throw new InvalidLimitsException(newDailyLimit, newPerTransactionLimit);
        }
        this.dailyLimit = newDailyLimit;
        this.perTransactionLimit = newPerTransactionLimit;
    }
    public Currency getCode() {
        return code;
    }

    public BigDecimal getDailyLimit() {
        return dailyLimit;
    }

    public BigDecimal getPerTransactionLimit() {
        return perTransactionLimit;
    }
}
