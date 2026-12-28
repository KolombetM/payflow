package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.outbox.OutboxEvent;
import dev.kolombetm.payflow.outbox.OutboxEventRepository;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class WebhookDeliveryService {
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final WebhookProperties webhookProperties;
    private final WebhookEndpointRepository webhookEndpointRepository;
    private final WebhookRetryPolicy webhookRetryPolicy;

    public WebhookDeliveryService(WebhookDeliveryRepository webhookDeliveryRepository, OutboxEventRepository outboxEventRepository, WebhookProperties webhookProperties, WebhookEndpointRepository webhookEndpointRepository, WebhookRetryPolicy webhookRetryPolicy) {
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.webhookProperties = webhookProperties;
        this.webhookEndpointRepository = webhookEndpointRepository;
        this.webhookRetryPolicy = webhookRetryPolicy;
    }

    @Transactional
    public List<DeliveryTask> claimDue(Instant now) {
        List<WebhookDelivery> due = webhookDeliveryRepository.findDueForUpdate(now, webhookProperties.batchSize());
        if (due.isEmpty()) {
            return List.of();
        }

        Set<UUID> endpointIds = due.stream().map(WebhookDelivery::getEndpointId).collect(Collectors.toSet());
        Set<UUID> eventIds = due.stream().map(WebhookDelivery::getEventId).collect(Collectors.toSet());

        Map<UUID, WebhookEndpoint> endpoints = webhookEndpointRepository.findAllById(endpointIds).stream()
                .collect(Collectors.toMap(WebhookEndpoint::getId, Function.identity()));
        Map<UUID, OutboxEvent> events = outboxEventRepository.findAllById(eventIds).stream()
                .collect(Collectors.toMap(OutboxEvent::getId, Function.identity()));

        Instant leaseUntil = now.plus(webhookProperties.lease());
        List<DeliveryTask> tasks = new ArrayList<>();
        for (WebhookDelivery delivery : due) {
            WebhookEndpoint endpoint = endpoints.get(delivery.getEndpointId());
            if (!endpoint.isActive()) {
                delivery.cancel("Endpoint deactivated");
                continue;
            }
            OutboxEvent event = events.get(delivery.getEventId());
            delivery.lease(leaseUntil);
            tasks.add(new DeliveryTask(delivery.getId(), endpoint.getUrl(), endpoint.getSecret(),
                    event.getId(), event.getEventType(), event.getPayload()));
        }
        return tasks;
    }

    @Transactional
    public void recordResult(UUID deliveryId, WebhookSendResult result, Instant now) {
        WebhookDelivery delivery = webhookDeliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new IllegalStateException("Webhook delivery " + deliveryId + " not found"));

        if (result.success()) {
            delivery.markSucceeded(result.statusCode(), now);
            return;
        }

        int attemptNumber = delivery.getAttempts() + 1;
        Instant next = webhookRetryPolicy.nextAttemptAt(attemptNumber, now);
        if (next == null) {
            delivery.markFailed(result.statusCode(), result.error(), now);
        } else {
            delivery.scheduleRetry(result.statusCode(), result.error(), now, next);
        }
    }
}
