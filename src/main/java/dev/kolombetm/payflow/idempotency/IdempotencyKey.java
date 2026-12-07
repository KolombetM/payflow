package dev.kolombetm.payflow.idempotency;

import jakarta.persistence.*;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="idempotency_keys")
public class IdempotencyKey {
    @EmbeddedId
    private IdempotencyKeyId key;
    private UUID paymentId;
    private Instant createdAt;

    protected IdempotencyKey() {}
    public IdempotencyKey(UUID userId, String key, UUID paymentId, Instant createdAt) {
        this.key = new IdempotencyKeyId(userId, key);
        this.paymentId = paymentId;
        this.createdAt = createdAt;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public IdempotencyKeyId getKey() {
        return key;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
