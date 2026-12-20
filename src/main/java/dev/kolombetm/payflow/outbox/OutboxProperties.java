package dev.kolombetm.payflow.outbox;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "payflow.outbox")
public record OutboxProperties(
        @Positive int batchSize
) {
}
