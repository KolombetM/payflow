package dev.kolombetm.payflow.idempotency;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "payflow.idempotency")
public record IdempotencyProperties(
        @NotNull Duration retention,
        @NotNull int cleanupBatchSize
) {
}
