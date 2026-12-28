package dev.kolombetm.payflow.webhook;


import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebhookEndpointRepository extends Repository<WebhookEndpoint, UUID> {
    WebhookEndpoint save(WebhookEndpoint webhookEndpoint);

    List<WebhookEndpoint> findByOwnerIdAndActiveTrue(UUID ownerId);

    Optional<WebhookEndpoint> findByIdAndOwnerIdAndActiveTrue(UUID id, UUID ownerId);

    List<WebhookEndpoint> findByOwnerIdAndActiveTrueOrderByCreatedAtDesc(UUID ownerId);

    List<WebhookEndpoint> findAllById(Iterable<UUID> ids);
}
