package dev.kolombetm.payflow.webhook;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

@Component
public class WebhookSigner {
    private static final String ALGORITHM = "HmacSHA256";
    private final Clock clock;

    public WebhookSigner(Clock clock) {
        this.clock = clock;
    }

    public String sign(String secret, long timestamp, String body) {
        String hex = HexFormat.of().formatHex(hmac(secret, timestamp, body));
        return "t=" + timestamp + ",v1=" + hex;
    }

    private byte[] hmac(String secret, long timestamp, String body) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            String dataToSign = timestamp + "." + body;
            return mac.doFinal(dataToSign.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    public boolean verify(String secret, String header, String body, Duration tolerance) {
        if (header == null || header.isBlank()) {
            return false;
        }

        Map<String, String> parts = new HashMap<>();
        for (String part : header.split(",")) {
            String[] keyValue = part.split("=", 2);
            if (keyValue.length == 2) {
                parts.put(keyValue[0].trim(), keyValue[1].trim());
            }
        }

        String t = parts.get("t");
        String v1 = parts.get("v1");
        if (t == null || v1 == null) {
            return false;
        }

        long timestamp;
        byte[] received;
        try {
            timestamp = Long.parseLong(t);
            received = HexFormat.of().parseHex(v1);
        } catch (IllegalArgumentException e) {
            return false;
        }

        Instant signedAt = Instant.ofEpochSecond(timestamp);
        Instant now = Instant.now(clock);
        if (Duration.between(signedAt, now).abs().compareTo(tolerance) > 0) {
            return false;
        }

        byte[] expected = hmac(secret, timestamp, body);
        return MessageDigest.isEqual(expected, received);
    }
}
