package dev.kolombetm.payflow.account;

import dev.kolombetm.payflow.common.BusinessRuleException;

import java.util.Currency;

public class UnsupportedCurrencyException extends BusinessRuleException {
    public UnsupportedCurrencyException(Currency currency) {
        super("Unsupported currency: " + currency.toString());
    }
}
