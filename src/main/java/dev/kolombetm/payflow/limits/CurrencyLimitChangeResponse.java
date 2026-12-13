package dev.kolombetm.payflow.limits;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public record CurrencyLimitChangeResponse(
        UUID id,
        Currency currency,
        BigDecimal oldDailyLimit,
        BigDecimal oldPerTransactionLimit,
        BigDecimal newDailyLimit,
        BigDecimal newPerTransactionLimit,
        UUID changedBy,
        Instant changedAt,
        String reason
) {
    public static CurrencyLimitChangeResponse from(CurrencyLimitChange currencyLimitChange) {
        return new CurrencyLimitChangeResponse(currencyLimitChange.getId(), currencyLimitChange.getCurrency(), currencyLimitChange.getOldDailyLimit(),
                currencyLimitChange.getOldPerTransactionLimit(), currencyLimitChange.getNewDailyLimit(), currencyLimitChange.getNewPerTransactionLimit(),
                currencyLimitChange.getChangedBy(), currencyLimitChange.getChangedAt(), currencyLimitChange.getReason());
    }
}
