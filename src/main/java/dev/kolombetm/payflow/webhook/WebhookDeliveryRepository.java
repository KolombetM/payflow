package dev.kolombetm.payflow.webhook;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebhookDeliveryRepository extends Repository<WebhookDelivery, UUID> {
    WebhookDelivery save(WebhookDelivery entity);

    List<WebhookDelivery> findByEventId(UUID eventId);

    @Query(value = """
            select * from webhook_deliveries
            where status = 'PENDING' and next_attempt_at <= :now
            order by next_attempt_at
            limit :batchSize
            for update skip locked
            """, nativeQuery = true)
    List<WebhookDelivery> findDueForUpdate(Instant now, int batchSize);

    Optional<WebhookDelivery> findById(UUID id);
}
