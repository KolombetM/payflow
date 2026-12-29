package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.webhook.WebhookDispatcher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WebhookDeliveryJob {
    private final WebhookDispatcher webhookDispatcher;

    public WebhookDeliveryJob(WebhookDispatcher webhookDispatcher) {
        this.webhookDispatcher = webhookDispatcher;
    }

    @Scheduled(fixedDelayString = "${payflow.webhooks.delivery-delay}")
    void run() {
        webhookDispatcher.dispatchBatch();
    }
}
