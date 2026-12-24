package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.outbox.EventType;
import dev.kolombetm.payflow.outbox.OutboxEvent;
import dev.kolombetm.payflow.outbox.OutboxEventPublisher;
import dev.kolombetm.payflow.outbox.PaymentCompletedPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
public class WebhookFanOutPublisher implements OutboxEventPublisher {
    private final JsonMapper jsonMapper;
    private final AccountService accountService;
    private final WebhookEndpointRepository webhookEndpointRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final Clock clock;

    private static final Logger log = LoggerFactory.getLogger(WebhookFanOutPublisher.class);

    public WebhookFanOutPublisher(JsonMapper jsonMapper, AccountService accountService, WebhookEndpointRepository webhookEndpointRepository, WebhookDeliveryRepository webhookDeliveryRepository, Clock clock ) {
        this.jsonMapper = jsonMapper;
        this.accountService = accountService;
        this.webhookEndpointRepository = webhookEndpointRepository;
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.clock = clock;
    }

    @Override
    public void publish(OutboxEvent event) {
        if (!event.getEventType().equals(EventType.PAYMENT_COMPLETED)) {
            throw new IllegalStateException("Unsupported event type: " + event.getEventType());
        }

        PaymentCompletedPayload payload =
                jsonMapper.readValue(event.getPayload(), PaymentCompletedPayload.class);

        Set<UUID> accountIds = new HashSet<>();
        accountIds.add(payload.fromAccountId());
        accountIds.add(payload.toAccountId());

        List<UUID> owners = accountService.findOwnerIds(accountIds);
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        int created = 0;
        for  (UUID userId : owners) {
            List<WebhookEndpoint> endpoints = webhookEndpointRepository.findByOwnerIdAndActiveTrue(userId);
            for (WebhookEndpoint endpoint : endpoints) {
                webhookDeliveryRepository.save(WebhookDelivery.pending(event.getId(), endpoint.getId(), now));
                created++;
            }
        }
        log.debug("Outbox event {}: created {} webhook deliveries", event.getId(), created);
    }
}
