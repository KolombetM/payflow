package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.webhook.WebhookDispatcher;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WebhookDeliveryJob {
    private final WebhookDispatcher webhookDispatcher;

    public WebhookDeliveryJob(WebhookDispatcher webhookDispatcher) {
        this.webhookDispatcher = webhookDispatcher;
    }

    @SchedulerLock(name = "WebhookDeliveryJob", lockAtMostFor = "500s")
    @Scheduled(fixedDelayString = "${payflow.webhooks.delivery-delay}")
    void run() {
        webhookDispatcher.dispatchBatch();
    }
}
