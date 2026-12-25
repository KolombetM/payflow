package dev.kolombetm.payflow.webhook;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignerTest {
    private static final String SECRET = "whsec_test";
    private static final long TIMESTAMP = 1735150000L;
    private static final String BODY = "{\"paymentId\":\"p1\"}";
    private static final Duration TOLERANCE = Duration.ofMinutes(5);

    private final WebhookSigner signer = signerAt(Instant.ofEpochSecond(TIMESTAMP));

    private static WebhookSigner signerAt(Instant now) {
        return new WebhookSigner(Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void signReturnsKnownValue() {
        assertThat(signer.sign(SECRET, TIMESTAMP, BODY))
                .isEqualTo("t=1735150000,v1=157bdb725a31813217b4a3904dd11a9c34c7515a2aec7281994e32a13b9ae194");
    }

    @Test
    void verifyAcceptsOwnSignature() {
        String header = signer.sign(SECRET, TIMESTAMP, BODY);

        assertThat(signer.verify(SECRET, header, BODY, TOLERANCE)).isTrue();
    }

    @Test
    void verifyRejectsOldTimestamp() {
        String header = signer.sign(SECRET, TIMESTAMP, BODY);
        WebhookSigner sixMinutesLater = signerAt(Instant.ofEpochSecond(TIMESTAMP).plus(Duration.ofMinutes(6)));

        assertThat(sixMinutesLater.verify(SECRET, header, BODY, TOLERANCE)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "t=abc,v1=00", "v1=00", "t=1735150000"})
    void verifyRejectsBadHeaders(String header) {
        assertThat(signer.verify(SECRET, header, BODY, TOLERANCE)).isFalse();
    }

    @Test
    void signReturnsHeaderInExpectedFormat() {
        assertThat(signer.sign(SECRET, TIMESTAMP, BODY))
                .matches("t=\\d+,v1=[0-9a-f]{64}");
    }

    @Test
    void verifyRejectsChangedBody() {
        String header = signer.sign(SECRET, TIMESTAMP, BODY);
        String changedBody = "{\"paymentId\":\"p2\"}";

        assertThat(signer.verify(SECRET, header, changedBody, TOLERANCE)).isFalse();
    }

    @Test
    void verifyRejectsWrongSecret() {
        String header = signer.sign(SECRET, TIMESTAMP, BODY);

        assertThat(signer.verify("whsec_other", header, BODY, TOLERANCE)).isFalse();
    }

    @Test
    void verifyRejectsFutureTimestamp() {
        String header = signer.sign(SECRET, TIMESTAMP, BODY);
        WebhookSigner sixMinutesEarlier = signerAt(Instant.ofEpochSecond(TIMESTAMP).minus(Duration.ofMinutes(6)));

        assertThat(sixMinutesEarlier.verify(SECRET, header, BODY, TOLERANCE)).isFalse();
    }
}