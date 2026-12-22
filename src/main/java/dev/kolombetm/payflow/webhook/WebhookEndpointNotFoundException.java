package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.common.NotFoundException;

import java.util.UUID;

public class WebhookEndpointNotFoundException extends NotFoundException {
    public WebhookEndpointNotFoundException(UUID id) {
        super("Webhook endpoint not found with id: " + id);
    }
}
