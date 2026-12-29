package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.kyc.MockKycProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class WebhookDispatcher {
    private final Clock clock;
    private final WebhookDeliveryService webhookDeliveryService;
    private final WebhookSender webhookSender;
    private final Logger log = LoggerFactory.getLogger(WebhookDispatcher.class);

    public WebhookDispatcher(Clock clock, WebhookDeliveryService webhookDeliveryService, WebhookSender webhookSender) {
        this.clock = clock;
        this.webhookDeliveryService = webhookDeliveryService;
        this.webhookSender = webhookSender;
    }

    public int dispatchBatch() {
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        List<DeliveryTask> tasks = webhookDeliveryService.claimDue(now);
        for (DeliveryTask task : tasks) {
            WebhookSendResult result = webhookSender.send(task.url(), task.secret(), task.eventId(), task.eventType(), task.payload());
            try {
                webhookDeliveryService.recordResult(task.deliveryId(), result, Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
            } catch (RuntimeException ex) {
                log.error("Failed to record result of webhook delivery {}", task.deliveryId(), ex);
            }
        }
        return tasks.size();
    }
}
