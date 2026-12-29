package dev.kolombetm.payflow.webhook;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import dev.kolombetm.payflow.outbox.EventType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

public class WebhookSenderTest {
    private static final String SECRET = "whsec_test";
    private static final UUID EVENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String PAYLOAD = "{\"paymentId\":\"p1\",\"amount\":\"500.00\"}";
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final WebhookSigner signer = new WebhookSigner(clock);

    record ReceivedRequest(String method, String path, Headers headers, String body) {}
    private final List<ReceivedRequest> received = new CopyOnWriteArrayList<>();

    private volatile int responseStatus;
    private volatile String responseLocation;
    private volatile long responseDelayMillis;

    private HttpServer server;
    private String url;

    @BeforeEach
    void startServer() throws IOException {
        responseStatus = 200;
        responseLocation = null;
        responseDelayMillis = 0;

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            received.add(new ReceivedRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders(),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            try {
                Thread.sleep(responseDelayMillis);
                if (responseLocation != null) {
                    exchange.getResponseHeaders().add("Location", responseLocation);
                }
                exchange.sendResponseHeaders(responseStatus, -1);
            } catch (InterruptedException | IOException ignored) {
            } finally {
                exchange.close();
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort() + "/hook";
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private WebhookSender sender(boolean allowPrivateAddresses) {
        WebhookProperties properties = new WebhookProperties(
                Duration.ofSeconds(1), Duration.ofMillis(300), allowPrivateAddresses, 8,
                Duration.ofSeconds(30), Duration.ofHours(1), Duration.ofMinutes(1), 50);
        RestClient restClient = new WebhookClientConfig().webhookRestClient(properties);
        return new WebhookSender(restClient, signer, properties, clock);
    }

    @Test
    void sendsSignedPostAndReturnsSuccess() {
        WebhookSendResult result = sender(true)
                .send(url, SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isTrue();
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(result.error()).isNull();

        assertThat(received).hasSize(1);
        ReceivedRequest request = received.getFirst();

        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.path()).isEqualTo("/hook");
        assertThat(request.body()).isEqualTo(PAYLOAD);

        assertThat(request.headers().getFirst("Content-Type")).startsWith("application/json");
        assertThat(request.headers().getFirst("PayFlow-Event-Id")).isEqualTo(EVENT_ID.toString());
        assertThat(request.headers().getFirst("PayFlow-Event-Type")).isEqualTo("PAYMENT_COMPLETED");

        String signatureHeader = request.headers().getFirst("PayFlow-Signature");
        assertThat(signer.verify(SECRET, signatureHeader, request.body(), Duration.ofMinutes(5))).isTrue();
    }

    @Test
    void returnsFailureWithStatusOnServerError() {
        responseStatus = 500;

        WebhookSendResult result = sender(true)
                .send(url, SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isFalse();
        assertThat(result.statusCode()).isEqualTo(500);
    }

    @Test
    void doesNotFollowRedirects() {
        responseStatus = 302;
        responseLocation = "/other";

        WebhookSendResult result = sender(true)
                .send(url, SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isFalse();
        assertThat(result.statusCode()).isEqualTo(302);

        assertThat(received).extracting(ReceivedRequest::path).containsExactly("/hook");
    }

    @Test
    void returnsFailureWithoutStatusOnTimeout() {
        responseDelayMillis = 1000;

        WebhookSendResult result = sender(true)
                .send(url, SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isFalse();
        assertThat(result.statusCode()).isNull();
        assertThat(result.error()).isNotNull();
    }

    @Test
    void returnsFailureWhenNothingListens() throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }

        WebhookSendResult result = sender(true)
                .send("http://127.0.0.1:" + freePort + "/hook", SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isFalse();
        assertThat(result.statusCode()).isNull();
    }

    @Test
    void rejectsPrivateAddressWithoutSending() {
        WebhookSendResult result = sender(false)
                .send(url, SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("Private or local address");

        assertThat(received).hasSize(0);
    }

    @Test
    void returnsFailureForUnknownHost() {
        WebhookSendResult result = sender(false)
                .send("http://does-not-exist.invalid/hook", SECRET, EVENT_ID, EventType.PAYMENT_COMPLETED, PAYLOAD);

        assertThat(result.success()).isFalse();
        assertThat(result.error()).startsWith("Unknown host");

        assertThat(received).hasSize(0);
    }
}
