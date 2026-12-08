package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.ledger.ReconciliationReport;
import dev.kolombetm.payflow.ledger.ReconciliationService;
import dev.kolombetm.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminController.class)
@Import(SecurityConfig.class)
public class AdminControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ReconciliationService reconciliationService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    private static RequestPostProcessor asAdmin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static RequestPostProcessor asUser() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Test
    public void getReportReturnsReportWhenCalledWithAdminUser() throws Exception {
        ReconciliationReport report = new ReconciliationReport(List.of(), List.of(), List.of());
        when(reconciliationService.check()).thenReturn(report);

        mockMvc.perform(get("/admin/reconciliation")
                .with(asAdmin()))
                .andExpect(status().isOk());

        verify(reconciliationService, times(1)).check();
    }

    @Test
    public void getReportReturns403WhenCalledWithNotAdminUser() throws Exception {
        mockMvc.perform(get("/admin/reconciliation")
                        .with(asUser()))
                .andExpect(status().isForbidden());

        verify(reconciliationService, never()).check();
    }

    @Test
    public void getReportReturns401WhenCalledWithoutToken() throws Exception {
        mockMvc.perform(get("/admin/reconciliation"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(reconciliationService);
    }
}
