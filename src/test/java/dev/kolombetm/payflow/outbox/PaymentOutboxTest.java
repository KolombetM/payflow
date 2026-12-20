package dev.kolombetm.payflow.outbox;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.account.InsufficientFundsException;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@WithMockUser(roles = "USER")
public class PaymentOutboxTest {
    @Autowired
    private AccountService accountService;
    @Autowired
    private UserService userService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private OutboxRelay outboxRelay;
    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private OutboxService outboxService;

    private AppUser admin;
    private AppUser user;
    private Account fromAccount;
    private Account toAccount;
    private Currency EUR = Currency.getInstance("EUR");

    @BeforeEach
    void setUp() {
        admin = user = userService.createUser("test@email" + UUID.randomUUID() + ".com", "password123", UserRole.USER);
        admin = userService.createUser("test@email" + UUID.randomUUID() + ".com", "password123", UserRole.ADMIN);
        fromAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Bob", EUR));
        toAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Rick", EUR));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void depositWritesOnePaymentCompletedEvent() {
        Payment deposit = paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100.00")), UUID.randomUUID().toString(), admin.getId());
        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(deposit.getId());
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEventType()).isEqualTo(EventType.PAYMENT_COMPLETED);
        assertThat(events.getFirst().getPublishedAt()).isNull();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void transferWritesOnePaymentCompletedEvent() {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100.00")), UUID.randomUUID().toString(), admin.getId());
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("50.00")), UUID.randomUUID().toString(), user.getId());

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment.getId());
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEventType()).isEqualTo(EventType.PAYMENT_COMPLETED);
        assertThat(events.getFirst().getPublishedAt()).isNull();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void retryWithSameIdempotencyKeyWritesNoSecondEvent() {
        String key = UUID.randomUUID().toString();
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100.00")), UUID.randomUUID().toString(), admin.getId());
        Payment payment1 = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("50.00")), key, user.getId());
        Payment payment2 = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("50.00")), key, user.getId());

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment1.getId());
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEventType()).isEqualTo(EventType.PAYMENT_COMPLETED);
        assertThat(events.getFirst().getPublishedAt()).isNull();
    }

    @Test
    void rejectedTransferWritesNoEvent() {
        long before = outboxEventRepository.count();

        assertThatThrownBy(() -> {
            paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("600.00")), UUID.randomUUID().toString(), user.getId());
        }).isInstanceOf(InsufficientFundsException.class);

        long after = outboxEventRepository.count();
        assertThat(after).isEqualTo(before);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void relayPublishesEventAndSetsPublishedAt() {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100.00")), UUID.randomUUID().toString(), admin.getId());
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("50.00")), UUID.randomUUID().toString(), user.getId());

        while (outboxRelay.publishBatch() > 0) {/* publish all events */}

        List<OutboxEvent> events = outboxEventRepository.findByAggregateId(payment.getId());
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getPublishedAt()).isNotNull();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void recordOutsideTransactionIsRejected() {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100.00")), UUID.randomUUID().toString(), admin.getId());
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("50.00")), UUID.randomUUID().toString(), user.getId());

        assertThatThrownBy(() -> outboxService.record(payment))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(outboxEventRepository.findByAggregateId(payment.getId())).hasSize(1);
    }
}
