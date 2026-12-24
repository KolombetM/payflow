package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.outbox.OutboxEvent;
import dev.kolombetm.payflow.outbox.OutboxEventRepository;
import dev.kolombetm.payflow.outbox.OutboxRelay;
import dev.kolombetm.payflow.payment.CreateDepositRequest;
import dev.kolombetm.payflow.payment.CreatePaymentRequest;
import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentService;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
@Import(TestcontainersConfiguration.class)
public class WebhookFanOutTest {
    @Autowired
    UserService userService;
    @Autowired
    AccountService accountService;
    @Autowired
    WebhookEndpointService webhookEndpointService;
    @Autowired
    PaymentService paymentService;
    @Autowired
    OutboxRelay outboxRelay;
    @Autowired
    OutboxEventRepository outboxEventRepository;
    @Autowired
    WebhookDeliveryRepository webhookDeliveryRepository;

    private AppUser userA;
    private AppUser userB;
    private AppUser admin;
    private Account accountA;
    private Account accountB;
    private WebhookEndpoint endpointA;
    private WebhookEndpoint endpointB1;
    private WebhookEndpoint endpointB2;

    private final Currency EUR = Currency.getInstance("EUR");

    @BeforeEach
    void setup() {
        userA = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);
        userB = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);
        admin = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.ADMIN);
        accountA = accountService.createAccount(userA.getId(), new CreateAccountRequest("Bob", EUR));
        accountB = accountService.createAccount(userB.getId(), new CreateAccountRequest("Bob", EUR));
        endpointA = webhookEndpointService.register(userA.getId(), "https://exampleA.com");
        endpointB1 = webhookEndpointService.register(userB.getId(), "https://exampleB.com");
        endpointB2 = webhookEndpointService.register(userB.getId(), "https://exampleC.com");
        paymentService.createDeposit(new CreateDepositRequest(accountA.getId(), new BigDecimal("500.00")), UUID.randomUUID().toString(), admin.getId());
    }

    @Test
    void notificationGoesToTwoEndpointsWhenPaymentCompeted() {
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(accountA.getId(), accountB.getId(), new BigDecimal("100.00")),UUID.randomUUID().toString(), userA.getId());

        while (outboxRelay.publishBatch() > 0) { }

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment.getId());
        assertThat(events).hasSize(1);

        List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEventId(events.getFirst().getId());
        assertThat(deliveries)
                .extracting(WebhookDelivery::getEndpointId)
                .containsExactlyInAnyOrder(endpointA.getId(), endpointB1.getId(), endpointB2.getId());

        assertThat(deliveries).allSatisfy(d -> {
            assertThat(d.getStatus()).isEqualTo(DeliveryStatus.PENDING);
            assertThat(d.getAttempts()).isZero();
            assertThat(d.getNextAttemptAt()).isNotNull();
        });
    }

    @Test
    void depositNotificationGoesToRecipientOnly() {
        Payment deposit = paymentService.createDeposit(new CreateDepositRequest(accountA.getId(), new BigDecimal("500.00")), UUID.randomUUID().toString(), admin.getId());

        while (outboxRelay.publishBatch() > 0) { }

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(deposit.getId());
        assertThat(events).hasSize(1);

        List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEventId(events.getFirst().getId());

        assertThat(deliveries)
                .extracting(WebhookDelivery::getEndpointId)
                .containsExactly(endpointA.getId());
    }

    @Test
    void transferBetweenOneUserAccountsCreatesOneNotification() {
        Account accountA2 = accountService.createAccount(userA.getId(), new CreateAccountRequest("Bob", EUR));
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(accountA.getId(), accountA2.getId(), new BigDecimal("100.00")),UUID.randomUUID().toString(), userA.getId());

        while (outboxRelay.publishBatch() > 0) { }

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment.getId());
        assertThat(events).hasSize(1);

        List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEventId(events.getFirst().getId());

        assertThat(deliveries)
                .extracting(WebhookDelivery::getEndpointId)
                .containsExactly(endpointA.getId());
    }

    @Test
    void deactivatedEndpointDoNotGetNotification() {
        WebhookEndpoint endpointA2 = webhookEndpointService.register(userA.getId(), "https://exampleA2.com");
        webhookEndpointService.deactivate(endpointA2.getId(), userA.getId());

        Payment payment = paymentService.createPayment(new CreatePaymentRequest(accountA.getId(), accountB.getId(), new BigDecimal("100.00")),UUID.randomUUID().toString(), userA.getId());

        while (outboxRelay.publishBatch() > 0) { }

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment.getId());
        assertThat(events).hasSize(1);

        List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEventId(events.getFirst().getId());
        assertThat(deliveries)
                .extracting(WebhookDelivery::getEndpointId)
                .containsExactlyInAnyOrder(endpointA.getId(), endpointB1.getId(), endpointB2.getId());
    }

    @Test
    void transferBetweenUsersWithNoRegisterEndpointsDoNotTriggerNotifications() {
        userA = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);
        userB = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);

        accountA = accountService.createAccount(userA.getId(), new CreateAccountRequest("Bob", EUR));
        accountB = accountService.createAccount(userB.getId(), new CreateAccountRequest("Bob", EUR));

        paymentService.createDeposit(new CreateDepositRequest(accountA.getId(), new BigDecimal("500.00")), UUID.randomUUID().toString(), admin.getId());

        Payment payment = paymentService.createPayment(new CreatePaymentRequest(accountA.getId(), accountB.getId(), new BigDecimal("100.00")),UUID.randomUUID().toString(), userA.getId());

        while (outboxRelay.publishBatch() > 0) { }

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment.getId());
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getPublishedAt()).isNotNull();

        List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEventId(events.getFirst().getId());
        assertThat(deliveries).isEmpty();

    }
}
