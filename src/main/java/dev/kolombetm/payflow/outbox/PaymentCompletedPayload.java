package dev.kolombetm.payflow.outbox;

import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentType;

import java.time.Instant;
import java.util.UUID;

public record PaymentCompletedPayload(
        UUID paymentId,
        PaymentType type,
        String amount,
        UUID fromAccountId,
        UUID toAccountId,
        Instant createdAt
) {
    static PaymentCompletedPayload from(Payment payment) {
        return new PaymentCompletedPayload(
                payment.getId(),
                payment.getType(),
                payment.getAmount().toPlainString(),
                payment.getFromAccountId(),
                payment.getToAccountId(),
                payment.getCreatedAt());
    }
}