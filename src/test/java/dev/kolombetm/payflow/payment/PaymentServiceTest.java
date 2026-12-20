package dev.kolombetm.payflow.payment;

import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountNotFoundException;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.idempotency.IdempotencyKey;
import dev.kolombetm.payflow.idempotency.IdempotencyRepository;
import dev.kolombetm.payflow.ledger.LedgerService;
import dev.kolombetm.payflow.limits.CurrencyLimit;
import dev.kolombetm.payflow.limits.CurrencyLimitsRepository;
import dev.kolombetm.payflow.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PaymentServiceTest {
    @Mock
    AccountService accountService;
    @Mock
    PaymentRepository paymentRepository;
    @Mock
    LedgerService ledgerService;
    @Mock
    IdempotencyRepository idempotencyRepository;
    @Mock
    CurrencyLimitsRepository currencyLimitsRepository;
    @Mock
    OutboxService outboxService;

    private final UUID userId = UUID.randomUUID();

    PaymentService paymentService;

    final Currency CURRENCY = Currency.getInstance("EUR");

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);
        paymentService = new PaymentService(accountService, clock, currencyLimitsRepository,
                paymentRepository, ledgerService, idempotencyRepository, outboxService);
    }

    @Test
    void sameAccountTransferThrowsException() {
        Account account = new Account(userId, "Bob", CURRENCY);

        when(accountService.getByIdForUpdate(account.getId())).thenReturn(account);
        when(accountService.isOwner(account.getId(), userId)).thenReturn(true);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(account.getId(), account.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), userId)
        ).isInstanceOf(SameAccountTransferException.class);
        verify(accountService, never()).withdraw(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void paymentWithDifferentCurrencyThrowsException() {
        Account account = new Account(userId, "Bob", CURRENCY);
        Account account2 = new Account(userId, "Max", Currency.getInstance("CAD"));

        when(accountService.getByIdForUpdate(account.getId())).thenReturn(account);
        when(accountService.getByIdForUpdate(account2.getId())).thenReturn(account2);
        when(accountService.isOwner(account.getId(), userId)).thenReturn(true);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(account.getId(), account2.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), userId)
        ).isInstanceOf(DifferentCurrencyException.class);
        verify(accountService, never()).withdraw(any(), any());
        verify(accountService, never()).deposit(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void paymentExceedsPerTransactionLimitExceptionIsThrown() {
        Account bob = new Account(userId, "Bob", CURRENCY);
        Account max = new Account(userId, "Max", CURRENCY);

        when(currencyLimitsRepository.findByCode(CURRENCY)).thenReturn(Optional.of(new CurrencyLimit(CURRENCY, new BigDecimal("2500.00"), new BigDecimal("1000.00"))));
        when(accountService.getByIdForUpdate(bob.getId())).thenReturn(bob);
        when(accountService.getByIdForUpdate(max.getId())).thenReturn(max);
        when(accountService.isOwner(bob.getId(), userId)).thenReturn(true);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(bob.getId(), max.getId(), new BigDecimal("1000.01")), UUID.randomUUID().toString(), userId)
        ).isInstanceOf(PaymentExceedsPerTransactionLimitException.class);
        verify(accountService, never()).withdraw(any(), any());
        verify(accountService, never()).deposit(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void successfulPayment() {
        Account bob = new Account(userId, "Bob", CURRENCY);
        Account max = new Account(userId, "Max", CURRENCY);
        BigDecimal amount = new BigDecimal("1000.00");
        when(currencyLimitsRepository.findByCode(CURRENCY)).thenReturn(Optional.of(new CurrencyLimit(CURRENCY, new BigDecimal("2500.00"), new BigDecimal("1000.00"))));
        String idempotencyKey = UUID.randomUUID().toString();

        when(accountService.getByIdForUpdate(bob.getId())).thenReturn(bob);
        when(accountService.getByIdForUpdate(max.getId())).thenReturn(max);
        when(accountService.isOwner(bob.getId(), userId)).thenReturn(true);

        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.sumSpentSince(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);

        Payment result = paymentService.createPayment(new CreatePaymentRequest(bob.getId(), max.getId(), amount), idempotencyKey, userId);

        ArgumentCaptor<IdempotencyKey> keyCaptor = ArgumentCaptor.forClass(IdempotencyKey.class);
        verify(idempotencyRepository).save(keyCaptor.capture());

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(captor.capture());
        Payment payment = captor.getValue();

        assertThat(result).isSameAs(payment);
        assertThat(payment.getAmount()).isEqualTo(amount);
        assertThat(payment.getFromAccountId()).isEqualTo(bob.getId());
        assertThat(payment.getToAccountId()).isEqualTo(max.getId());
        assertThat(payment.getType()).isEqualTo(PaymentType.TRANSFER);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(payment.getCreatedAt()).isEqualTo(Instant.parse("2026-11-27T10:00:00Z"));
        assertThat(payment.getInitiatedBy()).isEqualTo(userId);

        assertThat(keyCaptor.getValue().getId().key()).isEqualTo(idempotencyKey);
        assertThat(keyCaptor.getValue().getId().userId()).isEqualTo(userId);
        assertThat(keyCaptor.getValue().getPaymentId()).isEqualTo(payment.getId());

        verify(accountService).withdraw(bob.getId(), amount);
        verify(accountService).deposit(max.getId(), amount);
        verify(ledgerService).record(payment);
    }

    @Test
    void findByAccountIdThrowsForForeignAccount() {
        UUID accountId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(accountService.getOwnedAccount(accountId, userId))
                .thenThrow(new AccountNotFoundException(accountId));

        assertThatThrownBy(() -> paymentService.findByAccountId(accountId, userId, PageRequest.of(0, 20)))
                .isInstanceOf(AccountNotFoundException.class);

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void findByAccountIdReturnsPageForOwnAccount() {
        UUID accountId = UUID.randomUUID();
        Account account = new Account(userId, "Bob", CURRENCY);
        when(accountService.getOwnedAccount(accountId, userId)).thenReturn(account);

        Payment payment = Payment.create(accountId, UUID.randomUUID(), new BigDecimal("10.00"),
                PaymentType.TRANSFER, Instant.parse("2026-12-05T10:00:00Z"), UUID.randomUUID());
        Page<Payment> page = new PageImpl<>(List.of(payment));
        when(paymentRepository.getAllPaymentsByAccountId(eq(accountId), any(Pageable.class))).thenReturn(page);

        Page<Payment> result = paymentService.findByAccountId(accountId, userId, PageRequest.of(0, 20));

        assertThat(result.getContent()).containsExactly(payment);
    }

    @Test
    void paymentFormAccountThatInitiatorDoesNotOwnReturnsError() {
        Account account = new Account(userId, "Bob", CURRENCY);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(account.getId(), account.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), UUID.randomUUID())
        ).isInstanceOf(AccountNotFoundException.class);

        verify(accountService, never()).withdraw(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void getByIdReturnsExceptionIfInitiatorUserIsNotPartOfThePayment() {
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10.00"),
                PaymentType.TRANSFER, Instant.parse("2026-12-05T10:00:00Z"), UUID.randomUUID());
        when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));

        assertThatThrownBy(() ->
                paymentService.getById(payment.getId(), UUID.randomUUID())
        ).isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    void getByIdReturnsPaymentWhenInitiatorIsPartOfThePaymentAsFromAccount() {
        UUID userIdFrom = UUID.randomUUID();
        UUID userIdTo = UUID.randomUUID();
        Account fromAccount = new Account(userIdFrom, "Bob", CURRENCY);
        Account toAccount = new Account(userIdTo, "Max", CURRENCY);
        Payment payment = Payment.create(fromAccount.getId(), toAccount.getId(), new BigDecimal("10.00"),
                PaymentType.TRANSFER, Instant.parse("2026-12-05T10:00:00Z"), UUID.randomUUID());

        when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));
        when(accountService.isOwner(fromAccount.getId(), userIdFrom)).thenReturn(true);

        assertThat(paymentService.getById(payment.getId(), userIdFrom)).isEqualTo(payment);
    }

    @Test
    void getByIdReturnsPaymentWhenInitiatorIsPartOfThePaymentAsToAccount() {
        UUID userIdFrom = UUID.randomUUID();
        UUID userIdTo = UUID.randomUUID();
        Account fromAccount = new Account(userIdFrom, "Bob", CURRENCY);
        Account toAccount = new Account(userIdTo, "Max", CURRENCY);
        Payment payment = Payment.create(fromAccount.getId(), toAccount.getId(), new BigDecimal("10.00"),
                PaymentType.TRANSFER, Instant.parse("2026-12-05T10:00:00Z"), UUID.randomUUID());

        when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));
        when(accountService.isOwner(fromAccount.getId(), userIdTo)).thenReturn(false);
        when(accountService.isOwner(toAccount.getId(), userIdTo)).thenReturn(true);

        assertThat(paymentService.getById(payment.getId(), userIdTo)).isEqualTo(payment);
    }
}
