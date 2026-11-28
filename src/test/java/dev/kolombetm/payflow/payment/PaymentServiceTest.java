package dev.kolombetm.payflow.payment;

import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.idempotency.IdempotencyKey;
import dev.kolombetm.payflow.idempotency.IdempotencyRepository;
import dev.kolombetm.payflow.ledger.LedgerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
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

    PaymentService paymentService;

    final Currency CURRENCY = Currency.getInstance("EUR");

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);
        PaymentLimitsProperties limits = new PaymentLimitsProperties(
                new BigDecimal("2500"), new BigDecimal("1000"), CURRENCY);
        paymentService = new PaymentService(accountService, clock, limits,
                paymentRepository, ledgerService, idempotencyRepository);
    }

    @Test
    void sameAccountTransferThrowsException() {
        Account account = new Account("Bob", CURRENCY);

        when(accountService.getByIdForUpdate(account.getId())).thenReturn(account);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(account.getId(), account.getId(), new BigDecimal("1000")), UUID.randomUUID().toString())
        ).isInstanceOf(SameAccountTransferException.class);
        verify(accountService, never()).withdraw(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void paymentWithDifferentCurrencyThrowsException() {
        Account account = new Account("Bob", CURRENCY);
        Account account2 = new Account("Max", Currency.getInstance("CAD"));

        when(accountService.getByIdForUpdate(account.getId())).thenReturn(account);
        when(accountService.getByIdForUpdate(account2.getId())).thenReturn(account2);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(account.getId(), account2.getId(), new BigDecimal("1000")), UUID.randomUUID().toString())
        ).isInstanceOf(DifferentCurrencyException.class);
        verify(accountService, never()).withdraw(any(), any());
        verify(accountService, never()).deposit(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void paymentExceedsPerTransactionLimitExceptionIsThrown() {
        Account account = new Account("Bob", CURRENCY);
        Account account2 = new Account("Max", CURRENCY);

        when(accountService.getByIdForUpdate(account.getId())).thenReturn(account);
        when(accountService.getByIdForUpdate(account2.getId())).thenReturn(account2);

        assertThatThrownBy(() ->
                paymentService.createPayment(new CreatePaymentRequest(account.getId(), account2.getId(), new BigDecimal("1000.01")), UUID.randomUUID().toString())
        ).isInstanceOf(PaymentExceedsPerTransactionLimitException.class);
        verify(accountService, never()).withdraw(any(), any());
        verify(accountService, never()).deposit(any(), any());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void successfulPayment() {
        Account account = new Account("Bob", CURRENCY);
        Account account2 = new Account("Max", CURRENCY);
        BigDecimal amount = new BigDecimal("1000.00");
        String idempotencyKey = UUID.randomUUID().toString();

        when(accountService.getByIdForUpdate(account.getId())).thenReturn(account);
        when(accountService.getByIdForUpdate(account2.getId())).thenReturn(account2);
        when(accountService.withdraw(eq(account.getId()), any())).thenReturn(account);
        when(accountService.deposit(eq(account2.getId()), any())).thenReturn(account2);

        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.sumSpentSince(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);

        paymentService.createPayment(new CreatePaymentRequest(account.getId(), account2.getId(), amount), idempotencyKey);

        ArgumentCaptor<IdempotencyKey> keyCaptor = ArgumentCaptor.forClass(IdempotencyKey.class);
        verify(idempotencyRepository).save(keyCaptor.capture());

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(captor.capture());
        Payment payment = captor.getValue();

        assertThat(payment.getAmount()).isEqualTo(amount);
        assertThat(payment.getFromAccountId()).isEqualTo(account.getId());
        assertThat(payment.getToAccountId()).isEqualTo(account2.getId());
        assertThat(payment.getType()).isEqualTo(PaymentType.TRANSFER);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);

        assertThat(keyCaptor.getValue().getKey()).isEqualTo(idempotencyKey);
        assertThat(keyCaptor.getValue().getPaymentId()).isEqualTo(payment.getId());

        verify(accountService).withdraw(account.getId(), amount);
        verify(accountService).deposit(account2.getId(), amount);
    }
}
