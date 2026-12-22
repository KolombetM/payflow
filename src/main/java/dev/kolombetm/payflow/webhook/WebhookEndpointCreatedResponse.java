package dev.kolombetm.payflow.webhook;

import java.time.Instant;
import java.util.UUID;

public record WebhookEndpointCreatedResponse(
        UUID id,
        String url,
        String secret,
        Instant createdAt
) {
}
