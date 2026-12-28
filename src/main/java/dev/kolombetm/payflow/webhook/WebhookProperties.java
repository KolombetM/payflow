package dev.kolombetm.payflow.webhook;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@ConfigurationProperties(prefix = "payflow.webhooks")
@Validated
public record WebhookProperties(
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        boolean allowPrivateAddresses,
        @Positive int maxAttempts,
        @NotNull Duration initialBackoff,
        @NotNull Duration maxBackoff,
        @NotNull Duration lease,
        @Positive int batchSize
) {
}
