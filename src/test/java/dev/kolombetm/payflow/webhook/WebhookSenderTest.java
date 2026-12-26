package dev.kolombetm.payflow.webhook;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public class WebhookSenderTest {
    private static final String SECRET = "whsec_test";
    private static final UUID EVENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String PAYLOAD = "{\"paymentId\":\"p1\",\"amount\":\"500.00\"}";
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final WebhookSigner signer = new WebhookSigner(clock);

    record ReceivedRequest(String method, String path, Headers headers, String body) {}
    private final List<ReceivedRequest> received = new CopyOnWriteArrayList<>();

    private volatile int responseStatus = 200;
    private volatile String responseLocation = null;
    private volatile long responseDelayMillis = 0;

    private HttpServer server;
    private String url;

    @BeforeEach
    void startServer() throws IOException {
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
                // клиент ушёл по таймауту или сервер остановлен — для теста не важно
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
                Duration.ofSeconds(1), Duration.ofMillis(300), allowPrivateAddresses);
        RestClient restClient = new WebhookClientConfig().webhookRestClient(properties);
        return new WebhookSender(restClient, signer, properties, clock);
    }
}
