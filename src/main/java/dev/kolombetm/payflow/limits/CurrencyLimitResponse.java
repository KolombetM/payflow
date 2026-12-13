package dev.kolombetm.payflow.limits;

import java.math.BigDecimal;
import java.util.Currency;

public record CurrencyLimitResponse(
     Currency currency,
     BigDecimal dailyLimit,
     BigDecimal perTransactionLimit
) {
    public static CurrencyLimitResponse from(CurrencyLimit currencyLimit) {
        return new CurrencyLimitResponse(currencyLimit.getCode(), currencyLimit.getDailyLimit(), currencyLimit.getPerTransactionLimit());
    }
}
