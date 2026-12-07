package dev.kolombetm.payflow.idempotency;

import dev.kolombetm.payflow.common.BusinessRuleException;

import java.math.BigDecimal;
import java.util.UUID;

public class IdempotencyKeyMismatchException extends BusinessRuleException {
    public IdempotencyKeyMismatchException(String idempotencyKey) {
        super("Idempotency key '" + idempotencyKey + "' was already used for a different request");
    }
}
