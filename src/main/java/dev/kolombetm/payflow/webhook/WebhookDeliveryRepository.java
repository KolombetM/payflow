package dev.kolombetm.payflow.webhook;

import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

public interface WebhookDeliveryRepository extends Repository<WebhookDelivery, UUID> {
    WebhookDelivery save(WebhookDelivery entity);
    List<WebhookDelivery> findByEventId(UUID eventId);
}
