package dev.kolombetm.payflow.webhook;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class WebhookRetryPolicy {
    private final WebhookProperties webhookProperties;

    public WebhookRetryPolicy(WebhookProperties webhookProperties) {
        this.webhookProperties = webhookProperties;
    }

    public Instant nextAttemptAt(int attemptsSoFar, Instant now) {
        if (attemptsSoFar >= webhookProperties.maxAttempts()) return null;
        long multiplier = 0;
        Duration delay = webhookProperties.initialBackoff();
        for (int i = 1; i <= attemptsSoFar; i++) {
            delay = delay.multipliedBy(multiplier);
            if (delay.compareTo(webhookProperties.maxBackoff()) >= 0) {
                delay = webhookProperties.maxBackoff();
                return now.plus(delay);
            }
        }
        return now.plus(delay);
    }

}
