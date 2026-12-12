package dev.kolombetm.payflow.limits;

import dev.kolombetm.payflow.common.NotFoundException;

import java.util.Currency;

public class CurrencyLimitsNotFoundException extends NotFoundException {
    public CurrencyLimitsNotFoundException(Currency currency) {
        super("Currency Limit not found for " + currency);
    }
}
