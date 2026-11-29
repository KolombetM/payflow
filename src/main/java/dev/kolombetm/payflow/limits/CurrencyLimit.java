package dev.kolombetm.payflow.limits;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Currency;

@Entity
@Table(name="currencyLimits")
public class CurrencyLimit {
    @Id
    @NotNull Currency code;
    @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal dailyLimit;
    @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal perTransactionLimit;
    protected CurrencyLimit(){}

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
