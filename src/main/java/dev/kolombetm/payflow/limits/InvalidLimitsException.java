package dev.kolombetm.payflow.limits;

import dev.kolombetm.payflow.common.BusinessRuleException;

import java.math.BigDecimal;

public class InvalidLimitsException extends BusinessRuleException {
    public InvalidLimitsException(BigDecimal dailyLimit, BigDecimal perTransactionLimit) {
        super("The per transaction limit " + perTransactionLimit.toPlainString() + " is greater than " + dailyLimit.toPlainString());
    }
}
