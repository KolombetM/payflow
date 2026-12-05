package dev.kolombetm.payflow.account;

import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentService;
import dev.kolombetm.payflow.payment.PaymentType;
import dev.kolombetm.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@WebMvcTest(controllers = AccountController.class)
@Import(SecurityConfig.class)
class AccountControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AccountService accountService;
    @MockitoBean
    PaymentService paymentService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    private final UUID userId = UUID.randomUUID();

    private static RequestPostProcessor asUser(UUID userId) {
        return jwt().jwt(j -> j.subject(userId.toString()));
    }

    @Test
    void createAccountReturns201WithLocation() throws Exception {
        Account account = new Account(userId, "Bob", Currency.getInstance("EUR"));
        when(accountService.createAccount(eq(userId), any())).thenReturn(account);

        mockMvc.perform(post("/accounts")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerName": "Bob", "currency": "EUR"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/accounts/" + account.getId()))
                .andExpect(jsonPath("$.ownerName").value("Bob"))
                .andExpect(jsonPath("$.currency").value("EUR"));

        verify(accountService).createAccount(eq(userId), any());
    }

    @Test
    void createAccountThrows400WithNoOwnerName() throws Exception {
        mockMvc.perform(post("/accounts")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerName": "", "currency": "EUR"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ownerName"))
                .andExpect(jsonPath("$.detail").value("Request validation failed"));

        verify(accountService, never()).createAccount(any(), any());
    }

    @Test
    void getAccountThrows404ForUnknownAccount() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(accountService.getById(accountId)).thenThrow(new AccountNotFoundException(accountId));
        mockMvc.perform(get("/accounts/" + accountId)
                        .with(asUser(userId)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.detail").value("Account " + accountId + " not found"));
    }

    @Test
    void paymentsPageHasStableJsonFormat() throws Exception {
        UUID accountId = UUID.randomUUID();
        Payment payment = Payment.create(accountId, UUID.randomUUID(), new BigDecimal("10.00"),
                PaymentType.TRANSFER, Instant.parse("2026-11-27T10:00:00Z"));

        Page<Payment> page = new PageImpl<>(List.of(payment), PageRequest.of(1, 2), 5);
        when(paymentService.findByAccountId(eq(accountId), any(), any())).thenReturn(page);

        mockMvc.perform(get("/accounts/{id}/payments", accountId)
                        .with(asUser(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(payment.getId().toString()))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.pageable").doesNotExist());

        verify(paymentService).findByAccountId(eq(accountId), eq(userId), any());
    }

    @Test
    void createAccountReturns422ForUnsupportedCurrency() throws Exception {
        when(accountService.createAccount(eq(userId), any())).thenThrow(new UnsupportedCurrencyException(Currency.getInstance("USD")));

        mockMvc.perform(post("/accounts")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerName": "BOB", "currency": "USD"}
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.detail").value("Unsupported currency: USD"));
    }

    @Test
    void createAccountReturns400ForInvalidCurrencyCode() throws Exception {
        mockMvc.perform(post("/accounts")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerName": "BOB", "currency": "XYZ"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE));

        verify(accountService, never()).createAccount(eq(userId), any());
    }

    @Test
    void unauthenticatedUserInteractionReturns401() throws Exception {
        mockMvc.perform(post("/accounts")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerName": "Bob", "currency": "EUR"}
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(accountService);
    }

    @Test
    void getOwnAccountReturns200() throws Exception {
        Account account = new Account(userId, "Bob", Currency.getInstance("EUR"));
        when(accountService.getOwnedAccount(account.getId(), userId)).thenReturn(account);

        mockMvc.perform(get("/accounts/{id}", account.getId())
                        .with(asUser(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.getId().toString()));

        verify(accountService).getOwnedAccount(account.getId(), userId);
    }

    @Test
    void getForeignOrUnknownAccountReturns404() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(accountService.getOwnedAccount(accountId, userId)).thenThrow(new AccountNotFoundException(accountId));

        mockMvc.perform(get("/accounts/{id}", accountId)
                        .with(asUser(userId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Account " + accountId + " not found"));
    }

    @Test
    void listReturnsOnlyServiceResultForCurrentUser() throws Exception {
        Account first = new Account(userId, "Main", Currency.getInstance("EUR"));
        Account second = new Account(userId, "Savings", Currency.getInstance("EUR"));
        when(accountService.findOwnedAccounts(eq(userId), any()))
                .thenReturn(new PageImpl<>(List.of(first, second)));

        mockMvc.perform(get("/accounts")
                        .with(asUser(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));

        verify(accountService).findOwnedAccounts(eq(userId), any());
    }

    @Test
    void listReturnsEmptyPageWhenUserHasNoAccounts() throws Exception {
        when(accountService.findOwnedAccounts(eq(userId), any())).thenReturn(Page.empty());

        mockMvc.perform(get("/accounts").with(asUser(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void createAccountWithoutTokenReturns401() throws Exception {
        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerName": "Bob", "currency": "EUR" }
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(accountService);
    }
}
