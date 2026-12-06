package dev.kolombetm.payflow.payment;

import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.InsufficientFundsException;
import dev.kolombetm.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
@Import(SecurityConfig.class)
class PaymentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    PaymentService paymentService;
    @MockitoBean
    AccountService accountService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    private final UUID userId = UUID.randomUUID();

    private RequestPostProcessor asUser(UUID userId) {
        return jwt().jwt(j -> j.subject(userId.toString()));
    }

    @Test
    void createPaymentReturns201WithLocation() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();
        Payment payment = Payment.create(from, to, new BigDecimal("50.00"), PaymentType.TRANSFER, Instant.now());
        when(paymentService.createPayment(any(), eq("key-1"), eq(userId))).thenReturn(payment);

        mockMvc.perform(post("/payments")
                        .with(asUser(userId))
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(from, to)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/payments/" + payment.getId()))
                .andExpect(jsonPath("$.amount").value(50.00));

        verify(paymentService).createPayment(any(), any(), eq(userId));
    }

    @Test
    void createPaymentThrows400WithNoIdempotencyKey() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();

        mockMvc.perform(post("/payments")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(from, to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Required header 'Idempotency-Key' is not present."));
        verify(paymentService, never()).createPayment(any(), any(), eq(userId));
    }

    @Test
    void createPaymentThrows400WithInvalidAmount() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();

        mockMvc.perform(post("/payments")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "key-1")
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": -50.00 }
                                """.formatted(from, to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("amount"))
                .andExpect(jsonPath("$.detail").value("Request validation failed"));
        verify(paymentService, never()).createPayment(any(), any(), eq(userId));
    }

    @Test
    void createPaymentThrows422WhenInsufficientFunds() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("50.00");
        Currency currency = Currency.getInstance("EUR");
        when(paymentService.createPayment(any(), any(), eq(userId))).thenThrow(new InsufficientFundsException(from, amount, currency));

        mockMvc.perform(post("/payments")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "key-1")
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(from, to)))
                .andExpect(status().is(422))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.detail").value("Account: " + from + " doesn't have enough funds. Requested: " + amount + " " + currency));
    }

    @Test
    void createPaymentThrows400WhenIdempotencyKeyIsTooLong() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();
        String key = "x".repeat(101);

        mockMvc.perform(post("/payments")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", key)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(from, to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("idempotencyKey"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE));

        verify(paymentService, never()).createPayment(any(), any(), eq(userId));
    }

    @Test
    void unauthenticatedUserInteractionReturns401() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();

        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(from, to)))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(paymentService);
    }

    @Test
    void getPaymentReturnsPayment() throws Exception {
        UUID from = UUID.randomUUID();
        UUID to = UUID.randomUUID();
        Payment payment = Payment.create(from, to, new BigDecimal("10.00"), PaymentType.TRANSFER, Instant.now());
        when(paymentService.getById(any(), any())).thenReturn(payment);

        mockMvc.perform(get("/payments/{id}", payment.getId())
                .with(asUser(userId)))
                .andExpect(status().isOk());
    }

    @Test
    void depositReturns201WhenDepositedMoney() throws Exception {
        Payment deposit = Payment.create(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10.00"), PaymentType.DEPOSIT, Instant.now());
        when(paymentService.createDeposit(any(), any(), any())).thenReturn(deposit);

        mockMvc.perform(post("/payments/deposits")
                .header("Idempotency-Key", "key-1")
                .contentType(MediaType.APPLICATION_JSON)
                .with(asUser(userId))
                .content("""
                        { "accountId": "%s", "amount": "%s" }
                        """.formatted(UUID.randomUUID(), "10.00")))
                .andExpect(status().isCreated());
    }
}
