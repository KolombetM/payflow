package dev.kolombetm.payflow.webhook;

import java.time.Instant;
import java.util.UUID;

public record WebhookEndpointResponse(
        UUID id,
        String url,
        Instant createdAt
) {
    public static WebhookEndpointResponse from(WebhookEndpoint endpoint) {
        return new WebhookEndpointResponse(endpoint.getId(), endpoint.getUrl(), endpoint.getCreatedAt());
    }
}
