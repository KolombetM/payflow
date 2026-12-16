package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.limits.*;
import dev.kolombetm.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminLimitsController.class)
@Import(SecurityConfig.class)
public class AdminLimitsControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    LimitsService limitsService;

    private static final Currency CHF = Currency.getInstance("CHF");
    private final UUID adminId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    private RequestPostProcessor asAdmin() {
        return jwt().jwt(j -> j.subject(adminId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private RequestPostProcessor asUser() {
        return jwt().jwt(j -> j.subject(userId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Test
    void updateReturns200WithNewLimitsWhenAdmin() throws Exception {
        CurrencyLimit updated = new CurrencyLimit(CHF, new BigDecimal("20000"), new BigDecimal("2000"));
        when(limitsService.updateCurrencyLimit(eq(CHF), any(), eq(adminId))).thenReturn(updated);

        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 20000, "perTransactionLimit": 2000, "reason": "ticket-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("CHF"))
                .andExpect(jsonPath("$.dailyLimit").value(20000))
                .andExpect(jsonPath("$.perTransactionLimit").value(2000));

        verify(limitsService).updateCurrencyLimit(eq(CHF),
                argThat(r -> r.dailyLimit().compareTo(new BigDecimal("20000")) == 0
                        && r.perTransactionLimit().compareTo(new BigDecimal("2000")) == 0
                        && r.reason().equals("ticket-1")),
                eq(adminId));
    }

    @Test
    void updateReturns403WhenUserIsNotAdmin() throws Exception {
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 20000, "perTransactionLimit": 2000, "reason": "ticket-1"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("Access denied"));

        verifyNoInteractions(limitsService);
    }

    @Test
    void updateReturns401WhenUserIsNotPresentedInRequest() throws Exception {
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 20000, "perTransactionLimit": 2000, "reason": "ticket-1"}
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(limitsService);
    }

    @Test
    void updateReturns400WhenDailyLimitIsNegative() throws Exception {
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": -1, "perTransactionLimit": 2000, "reason": "ticket-1"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(limitsService);
    }

    @Test
    void updateReturns400WhenThereIsNoReason() throws Exception {
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 10000, "perTransactionLimit": 2000, "reason": ""}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(limitsService);
    }

    @Test
    void updateReturns400WhenPerTransactionLimitIsNegative() throws Exception {
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 10000, "perTransactionLimit": -1, "reason": "ticket-1"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(limitsService);
    }

    @Test
    void updateReturnsInvalidLimitsException422WhenPerTransactionLimitIsGreaterThenDailyLimit() throws Exception {
        when(limitsService.updateCurrencyLimit(eq(CHF), any(), eq(adminId))).thenThrow(new InvalidLimitsException(new BigDecimal("10"), new BigDecimal("1000")));
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 10, "perTransactionLimit": 1000, "reason": "ticket-1"}
                                """))
                .andExpect(jsonPath("$.detail").value("The per transaction limit 1000 is greater than 10"))
                .andExpect(status().is(422));
    }

    @Test
    void updateReturnsCurrencyLimitsNotFoundException404WhenCurrencyDoesNotExists() throws Exception {
        when(limitsService.updateCurrencyLimit(eq(CHF), any(), eq(adminId))).thenThrow(CurrencyLimitsNotFoundException.class);
        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 10000, "perTransactionLimit": 1000, "reason": "ticket-1"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateReturns400WhenCurrencyIsNotValid() throws Exception {
        mockMvc.perform(put("/admin/limits/{currency}", "XYZ")
                        .with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 10000, "perTransactionLimit": 1000, "reason": "ticket-1"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(limitsService);
    }

    @Test
    void getCurrencyLimitReturns200WhenEverythingIsCorrect() throws Exception {
        CurrencyLimit limit = new CurrencyLimit(CHF, new BigDecimal("20000"), new BigDecimal("2000"));
        when(limitsService.getCurrencyLimit(CHF)).thenReturn(limit);

        mockMvc.perform(get("/admin/limits/{currency}", "CHF")
                        .with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("CHF"))
                .andExpect(jsonPath("$.dailyLimit").value(20000))
                .andExpect(jsonPath("$.perTransactionLimit").value(2000));

        verify(limitsService).getCurrencyLimit(CHF);
    }

    @Test
    void historyReturns200WithDefaultPagingNewestFirst() throws Exception {
        CurrencyLimitChange change = CurrencyLimitChange.create(CHF,
                new BigDecimal("10000"), new BigDecimal("1000"),
                new BigDecimal("20000"), new BigDecimal("2000"),
                adminId, Instant.parse("2026-12-14T10:00:00Z"), "ticket-1");

        Page<CurrencyLimitChange> page = new PageImpl<>(List.of(change), PageRequest.of(0, 20), 1);
        when(limitsService.getHistory(eq(CHF), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/admin/limits/{currency}/history", "CHF")
                        .with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reason").value("ticket-1"))
                .andExpect(jsonPath("$.content[0].changedBy").value(adminId.toString()))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(limitsService).getHistory(eq(CHF), captor.capture());
        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("changedAt"))
                .isNotNull()
                .extracting(Sort.Order::getDirection)
                .isEqualTo(Sort.Direction.DESC);
    }
}
