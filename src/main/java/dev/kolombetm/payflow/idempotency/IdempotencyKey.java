package dev.kolombetm.payflow.idempotency;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="idempotency_keys")
public class IdempotencyKey {
    @EmbeddedId
    private IdempotencyKeyId id;
    private UUID paymentId;
    private Instant createdAt;

    protected IdempotencyKey() {}
    public IdempotencyKey(UUID userId, String id, UUID paymentId, Instant createdAt) {
        this.id = new IdempotencyKeyId(userId, id);
        this.paymentId = paymentId;
        this.createdAt = createdAt;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public IdempotencyKeyId getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
