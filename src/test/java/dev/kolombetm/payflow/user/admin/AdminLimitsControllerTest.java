package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.limits.CurrencyLimit;
import dev.kolombetm.payflow.limits.LimitsService;
import dev.kolombetm.payflow.limits.UpdateLimitRequest;
import dev.kolombetm.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    private RequestPostProcessor asAdmin() {
        return jwt().jwt(j -> j.subject(adminId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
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


}
