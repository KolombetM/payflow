package dev.kolombetm.payflow.idempotency;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "payflow.idempotency")
public record IdempotencyProperties(
        @NotNull Duration retention,
        @Positive int cleanupBatchSize
) {
}
