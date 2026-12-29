package dev.kolombetm.payflow.webhook;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.outbox.OutboxEvent;
import dev.kolombetm.payflow.outbox.OutboxEventRepository;
import dev.kolombetm.payflow.outbox.OutboxRelay;
import dev.kolombetm.payflow.outbox.PaymentCompletedPayload;
import dev.kolombetm.payflow.payment.CreateDepositRequest;
import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentService;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
@Import(TestcontainersConfiguration.class)
public class WebhookDispatchTest {
    @Autowired
    UserService userService;
    @Autowired
    AccountService accountService;
    @Autowired
    PaymentService paymentService;
    @Autowired
    WebhookEndpointService webhookEndpointService;
    @Autowired
    OutboxRelay outboxRelay;
    @Autowired
    OutboxEventRepository outboxEventRepository;
    @Autowired
    WebhookDeliveryRepository webhookDeliveryRepository;
    @Autowired
    WebhookDeliveryService webhookDeliveryService;
    @Autowired
    WebhookDispatcher webhookDispatcher;
    @Autowired
    JdbcTemplate jdbcTemplate;

    private AppUser user;
    private AppUser admin;
    private Account account;
    private WebhookEndpoint endpoint;
    private UUID deliveryId;
    private UUID eventId;
    private String payload;

    record ReceivedRequest(String method, String path, Headers headers, String body) {}
    private final List<WebhookDispatchTest.ReceivedRequest> received = new CopyOnWriteArrayList<>();

    private volatile int responseStatus;

    private HttpServer server;
    private String url;

    @BeforeEach
    void startServer() throws IOException {
        responseStatus = 200;

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            received.add(new WebhookDispatchTest.ReceivedRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders(),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            try (exchange) {
                exchange.sendResponseHeaders(responseStatus, -1);
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort() + "/hook";

        user = userService.createUser("user@test" + UUID.randomUUID() + ".com", "password123", UserRole.USER);
        admin = userService.createUser("user@test" + UUID.randomUUID() + ".com", "password123", UserRole.ADMIN);
        account = accountService.createAccount(user.getId(), new CreateAccountRequest("Bob", Currency.getInstance("EUR")));

        endpoint = webhookEndpointService.register(user.getId(), url);

        Payment deposit = paymentService.createDeposit(new CreateDepositRequest(account.getId(), new BigDecimal("500.00")), UUID.randomUUID().toString(), admin.getId());

        while (outboxRelay.publishBatch() > 0) {}

        OutboxEvent event = outboxEventRepository.findByAggregateId(deposit.getId()).getFirst();
        eventId = event.getId();
        payload = event.getPayload();

        deliveryId = webhookDeliveryRepository.findByEventId(eventId).getFirst().getId();

        jdbcTemplate.update("""
                update webhook_deliveries
                set next_attempt_at = now() + interval '100 years'
                where status = 'PENDING' and id <> ?
                """, deliveryId);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void deliversWebhookAndMarksSucceeded() {
        responseStatus = 200;
        int count = webhookDispatcher.dispatchBatch();

        assertThat(count).isEqualTo(1);
        assertThat(received.size()).isEqualTo(1);

        WebhookDispatchTest.ReceivedRequest request = received.getFirst();
        assertThat(request.headers().getFirst("PayFlow-Signature")).isNotEmpty();
        assertThat(request.headers().getFirst("PayFlow-Event-Id")).isEqualTo(eventId.toString());
        assertThat(request.body()).isEqualTo(payload);

        WebhookDelivery delivery = webhookDeliveryRepository.findById(deliveryId).orElseThrow();

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.SUCCEEDED);
        assertThat(delivery.getAttempts()).isEqualTo(1);
        assertThat(delivery.getLastResponseStatus()).isEqualTo(200);
        assertThat(delivery.getNextAttemptAt()).isNull();
        assertThat(delivery.getLastError()).isNull();
    }

    @Test
    void schedulesRetryWhenReceiverFails() {
        responseStatus = 500;
        int count = webhookDispatcher.dispatchBatch();

        assertThat(count).isEqualTo(1);
        assertThat(received.size()).isEqualTo(1);

        WebhookDelivery delivery = webhookDeliveryRepository.findById(deliveryId).orElseThrow();
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(delivery.getAttempts()).isEqualTo(1);
        assertThat(delivery.getLastResponseStatus()).isEqualTo(500);
        assertThat(delivery.getLastError()).isNotNull();
        assertThat(Duration.between(delivery.getLastAttemptAt(), delivery.getNextAttemptAt())).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void marksFailedAfterLastAttempt() {
        responseStatus = 500;
        jdbcTemplate.update("update webhook_deliveries set attempts = 8 where id = ?", deliveryId);
        int count = webhookDispatcher.dispatchBatch();

        assertThat(count).isEqualTo(1);
        assertThat(received.size()).isEqualTo(1);

        WebhookDelivery delivery = webhookDeliveryRepository.findById(deliveryId).orElseThrow();
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(delivery.getAttempts()).isEqualTo(8);
        assertThat(delivery.getNextAttemptAt()).isNull();
        assertThat(delivery.getLastResponseStatus()).isEqualTo(500);
    }

    @Test
    void cancelsDeliveryForDeactivatedEndpoint() {
        webhookEndpointService.deactivate(endpoint.getId(), user.getId());
        int count = webhookDispatcher.dispatchBatch();

        assertThat(count).isEqualTo(0);
        assertThat(received.size()).isEqualTo(0);

        WebhookDelivery delivery = webhookDeliveryRepository.findById(deliveryId).orElseThrow();
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(delivery.getLastError()).isEqualTo("Endpoint deactivated");
        assertThat(delivery.getAttempts()).isEqualTo(0);
        assertThat(delivery.getNextAttemptAt()).isNull();
    }

    @Test
    void claimedDeliveryIsNotClaimedAgain() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        List<DeliveryTask> first = webhookDeliveryService.claimDue(now);
        WebhookDelivery delivery = webhookDeliveryRepository.findById(first.getFirst().deliveryId()).orElseThrow();
        List<DeliveryTask> second = webhookDeliveryService.claimDue(now);

        assertThat(first).extracting(DeliveryTask::deliveryId).contains(deliveryId);
        assertThat(second).extracting(DeliveryTask::deliveryId).doesNotContain(deliveryId);

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(delivery.getAttempts()).isEqualTo(0);
        assertThat(delivery.getNextAttemptAt()).isEqualTo(now.plusSeconds(60));

    }
}
