package dev.kolombetm.payflow.webhook;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="webhook_endpoints")
public class WebhookEndpoint {
    @Id
    private UUID id;
    @Column(name="owner_id", nullable=false)
    private UUID ownerId;
    private String url;
    private String secret;
    private boolean active;
    @Column(name="created_at")
    private Instant createdAt;

    protected WebhookEndpoint() {}

    private WebhookEndpoint(UUID id, UUID ownerId, String url, String secret, boolean active, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.url = url;
        this.secret = secret;
        this.active = active;
        this.createdAt = createdAt;
    }

    public static WebhookEndpoint register(UUID ownerId, String url, String secret, Instant createdAt) {
        return new WebhookEndpoint(UUID.randomUUID(), ownerId, url, secret, true, createdAt);
    }

    public WebhookEndpoint deactivate() {
        this.active = false;
        return this;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getUrl() {
        return url;
    }

    public String getSecret() {
        return secret;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
