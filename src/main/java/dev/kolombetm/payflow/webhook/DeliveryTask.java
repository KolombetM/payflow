package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.outbox.EventType;

import java.util.UUID;

public record DeliveryTask(
        UUID deliveryId,
        String url,
        String secret,
        UUID eventId,
        EventType eventType,
        String payload
) {
}
