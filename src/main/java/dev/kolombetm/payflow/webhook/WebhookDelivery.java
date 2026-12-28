package dev.kolombetm.payflow.webhook;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webhook_deliveries")
public class WebhookDelivery {
    @Id
    private UUID id;
    @Column(name = "event_id", nullable = false)
    private UUID eventId;
    @Column(name = "endpoint_id", nullable = false)
    private UUID endpointId;
    @Enumerated(EnumType.STRING)
    private DeliveryStatus status;
    private int attempts;
    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;
    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;
    @Column(name = "last_response_status")
    private Integer lastResponseStatus;
    @Column(name = "last_error")
    private String lastError;
    @Column(name = "created_at")
    private Instant createdAt;

    protected WebhookDelivery() {}

    private WebhookDelivery(UUID id, UUID eventId, UUID endpointId, DeliveryStatus status, int attempts, Instant nextAttemptAt, Instant createdAt) {
        this.id = id;
        this.eventId = eventId;
        this.endpointId = endpointId;
        this.status = status;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.createdAt = createdAt;
    }

    public static WebhookDelivery pending(UUID eventId, UUID endpointId, Instant now) {
        return new WebhookDelivery(UUID.randomUUID(), eventId, endpointId,
                DeliveryStatus.PENDING, 0, now, now);
    }

    public void lease(Instant until) {
        if (this.getStatus() != DeliveryStatus.PENDING) {
            throw new IllegalStateException("Cannot lease Delivery that is not in PENDING state. Current status: " + this.getStatus());
        }
        this.nextAttemptAt = until;
    }

    public void markSucceeded(int responseStatus, Instant now) {
        this.lastResponseStatus = responseStatus;
        this.attempts = this.attempts + 1;
        this.lastAttemptAt = now;
        this.nextAttemptAt = null;
        this.status = DeliveryStatus.SUCCEEDED;
        this.lastError = null;
    }

    public WebhookDelivery scheduleRetry(Integer responseStatus, String error, Instant now, Instant nextAttemptAt) {
        this.attempts = this.attempts + 1;
        this.status = DeliveryStatus.PENDING;
        this.lastResponseStatus = responseStatus;
        this.lastError = cutErrorMessage(error);
        this.lastAttemptAt = now;
        this.nextAttemptAt = nextAttemptAt;
        return this;
    }

    public WebhookDelivery markFailed(Integer responseStatus, String error, Instant now) {
        this.attempts = this.attempts + 1;
        this.status = DeliveryStatus.FAILED;
        this.nextAttemptAt = null;
        this.lastError = cutErrorMessage(error);
        this.lastAttemptAt = now;
        this.lastResponseStatus = responseStatus;
        return this;
    }

    public void cancel(String reason) {
        this.status = DeliveryStatus.FAILED;
        this.nextAttemptAt = null;
        this.lastError = cutErrorMessage(reason);
    }

    private String cutErrorMessage(String errorMessage) {
        if (errorMessage != null && errorMessage.length() > 500) {
            return errorMessage.substring(0, 500);
        }
        return errorMessage;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getEndpointId() {
        return endpointId;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }

    public Integer getLastResponseStatus() {
        return lastResponseStatus;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
