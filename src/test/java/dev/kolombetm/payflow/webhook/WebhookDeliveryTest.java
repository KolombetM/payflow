package dev.kolombetm.payflow.webhook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class WebhookDeliveryTest {
    private WebhookDelivery webhookDelivery;

    @BeforeEach
    void setup() {
        webhookDelivery = WebhookDelivery.pending(UUID.randomUUID(), UUID.randomUUID(), Instant.now());
    }

    @Test
    void markSucceededSetsCorrectFields() {
        webhookDelivery.markSucceeded(200, Instant.now());
        assertThat(webhookDelivery.getStatus()).isEqualTo(DeliveryStatus.SUCCEEDED);
        assertThat(webhookDelivery.getAttempts()).isEqualTo(1);
        assertThat(webhookDelivery.getNextAttemptAt()).isNull();
        assertThat(webhookDelivery.getLastResponseStatus()).isEqualTo(200);
        assertThat(webhookDelivery.getLastError()).isNull();
    }

    @Test
    void scheduleRetrySetsCorrectFields() {
        Instant now = Instant.now();
        webhookDelivery.scheduleRetry(500, "Service is unavailable", now, now.plusSeconds(30));
        assertThat(webhookDelivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(webhookDelivery.getAttempts()).isEqualTo(1);
        assertThat(webhookDelivery.getNextAttemptAt()).isEqualTo(now.plusSeconds(30));
        assertThat(webhookDelivery.getLastResponseStatus()).isEqualTo(500);
        assertThat(webhookDelivery.getLastError()).isEqualTo("Service is unavailable");
    }

    @Test
    void markFailedSetsCorrectFields() {
        webhookDelivery.markFailed(500, "Service is unavailable", Instant.now());
        assertThat(webhookDelivery.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(webhookDelivery.getAttempts()).isEqualTo(1);
        assertThat(webhookDelivery.getNextAttemptAt()).isNull();
        assertThat(webhookDelivery.getLastResponseStatus()).isEqualTo(500);
        assertThat(webhookDelivery.getLastError()).isEqualTo("Service is unavailable");
    }

    @Test
    void cancelSetsCorrectFields() {
        webhookDelivery.cancel("Resource removed");
        assertThat(webhookDelivery.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(webhookDelivery.getNextAttemptAt()).isNull();
        assertThat(webhookDelivery.getAttempts()).isEqualTo(0);
        assertThat(webhookDelivery.getLastError()).isEqualTo("Resource removed");
    }

    @Test
    void leaseSetsCorrectFields() {
        Instant now = Instant.now();
        webhookDelivery.lease(now.plusSeconds(30));
        assertThat(webhookDelivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(webhookDelivery.getAttempts()).isEqualTo(0);
        assertThat(webhookDelivery.getNextAttemptAt()).isEqualTo(now.plusSeconds(30));
    }

    @Test
    void leaseThrowsAnErrorWhenStatusIsNotPending() {
        webhookDelivery.cancel("Resource removed");

        assertThatThrownBy(() -> {
            webhookDelivery.lease(Instant.now().plusSeconds(30));
        }).isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Cannot lease Delivery that is not in PENDING state. Current status:");
    }

    @Test
    void longErrorIsCutTo500Characters() {
        Instant now = Instant.parse("2026-12-29T10:00:00Z");
        WebhookDelivery delivery = WebhookDelivery.pending(UUID.randomUUID(), UUID.randomUUID(), now);
        String longError = "a".repeat(500) + "b".repeat(500);

        delivery.scheduleRetry(500, longError, now, now.plusSeconds(30));

        assertThat(delivery.getLastError())
                .hasSize(500)
                .isEqualTo("a".repeat(500));
    }
}
