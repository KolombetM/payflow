package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.ledger.ReconciliationReport;
import dev.kolombetm.payflow.ledger.ReconciliationRun;
import dev.kolombetm.payflow.ledger.ReconciliationRunService;
import dev.kolombetm.payflow.ledger.ReconciliationTrigger;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminController.class)
@Import(SecurityConfig.class)
public class AdminControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ReconciliationRunService reconciliationRunService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    private final UUID adminId = UUID.randomUUID();

    private RequestPostProcessor asAdmin() {
        return jwt().jwt(j -> j.subject(adminId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static RequestPostProcessor asUser() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Test
    void getReportRunsManualReconciliationAsAdmin() throws Exception {
        Instant now = Instant.parse("2026-12-19T10:00:00Z");
        ReconciliationRun run = ReconciliationRun.from(
                new ReconciliationReport(List.of(), List.of(), List.of()),
                ReconciliationTrigger.MANUAL, adminId, now, now);
        when(reconciliationRunService.runManual(adminId)).thenReturn(run);

        mockMvc.perform(get("/admin/reconciliation").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trigger").value("MANUAL"))
                .andExpect(jsonPath("$.consistent").value(true));

        verify(reconciliationRunService).runManual(adminId);
    }

    @Test
    void getReportReturns403WhenCalledWithNotAdminUser() throws Exception {
        mockMvc.perform(get("/admin/reconciliation").with(asUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reconciliationRunService);
    }

    @Test
    void getReportReturns401WhenCalledWithoutToken() throws Exception {
        mockMvc.perform(get("/admin/reconciliation"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(reconciliationRunService);
    }
}
