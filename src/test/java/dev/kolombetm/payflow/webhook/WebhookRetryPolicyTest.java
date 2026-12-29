package dev.kolombetm.payflow.webhook;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

public class WebhookRetryPolicyTest {
    private final WebhookProperties properties = new WebhookProperties(Duration.ofSeconds(2), Duration.ofSeconds(5), false,
            8, Duration.ofSeconds(30), Duration.ofMinutes(30), Duration.ofMinutes(1), 50);
    private final WebhookRetryPolicy retryPolicy = new WebhookRetryPolicy(properties);

    @Test
    void eachAttemptReturnsDoubleOfThePreviousTime() {
        Instant now = Instant.now();
        Instant duration = retryPolicy.nextAttemptAt(1, now);

        assertThat(duration.getEpochSecond()).isEqualTo(now.plusSeconds(30).getEpochSecond());

        duration = retryPolicy.nextAttemptAt(2, now);
        assertThat(duration.getEpochSecond()).isEqualTo(now.plusSeconds(60).getEpochSecond());

        duration = retryPolicy.nextAttemptAt(3, now);
        assertThat(duration.getEpochSecond()).isEqualTo(now.plusSeconds(120).getEpochSecond());

        duration = retryPolicy.nextAttemptAt(4, now);
        assertThat(duration.getEpochSecond()).isEqualTo(now.plusSeconds(240).getEpochSecond());
    }

    @Test
    void theUpperLimitIsThirtyMinutes() {
        Instant now = Instant.now();
        Instant duration = retryPolicy.nextAttemptAt(7, now);

        assertThat(duration.getEpochSecond()).isEqualTo(now.plusSeconds(1800).getEpochSecond());
    }

    @Test
    void retryPolicyReturnsNullWhenMaxAttemptsReached() {
        Instant now = Instant.now();
        Instant duration = retryPolicy.nextAttemptAt(8, now);

        assertThat(duration).isNull();
    }
}
