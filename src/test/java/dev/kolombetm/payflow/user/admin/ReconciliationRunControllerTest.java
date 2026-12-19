package dev.kolombetm.payflow.user.admin;

import com.github.dockerjava.api.exception.UnauthorizedException;
import dev.kolombetm.payflow.ledger.*;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReconciliationRunController.class)
@Import(SecurityConfig.class)
public class ReconciliationRunControllerTest {
    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    ReconciliationRunService reconciliationRunService;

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
    void postRunsManualReconciliationAndReturns201WhenCalledByAdmin() throws Exception {
        UUID accountId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T10:00:00Z");
        ReconciliationRun run = ReconciliationRun.from(
                new ReconciliationReport(List.of(), List.of(accountId), List.of()),
                ReconciliationTrigger.MANUAL, adminId, now, now);
        when(reconciliationRunService.runManual(adminId)).thenReturn(run);

        mockMvc.perform(post("/admin/reconciliation-runs").with(asAdmin()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/admin/reconciliation-runs/" + run.getId()))
                .andExpect(jsonPath("$.id").value(run.getId().toString()))
                .andExpect(jsonPath("$.trigger").value("MANUAL"))
                .andExpect(jsonPath("$.triggeredBy").value(adminId.toString()))
                .andExpect(jsonPath("$.consistent").value(false))
                .andExpect(jsonPath("$.discrepancies.length()").value(1))
                .andExpect(jsonPath("$.discrepancies[0].type").value("BALANCE_MISMATCH"))
                .andExpect(jsonPath("$.discrepancies[0].reference").value(accountId.toString()));

        verify(reconciliationRunService).runManual(adminId);
    }

    @Test
    void postDoesntRunReconciliationAndReturns403WhenCalledByUser() throws Exception {
        when(reconciliationRunService.runManual(adminId)).thenThrow(UnauthorizedException.class);

        mockMvc.perform(post("/admin/reconciliation-runs").with(asUser()))
                .andExpect(status().isForbidden());
    }

    @Test
    void postDoesntRunReconciliationAndReturns401WhenCalledWithoutToken() throws Exception {
        mockMvc.perform(post("/admin/reconciliation-runs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getRunsReturnsPageWithDefaultPaging() throws Exception {
        Instant now = Instant.parse("2026-12-19T10:00:00Z");
        ReconciliationRun run = ReconciliationRun.from(
                new ReconciliationReport(List.of(), List.of(), List.of()),
                ReconciliationTrigger.SCHEDULED, null, now, now);
        Page<ReconciliationRun> page = new PageImpl<>(List.of(run), PageRequest.of(0, 20), 1);
        when(reconciliationRunService.findRuns(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/admin/reconciliation-runs").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(run.getId().toString()))
                .andExpect(jsonPath("$.content[0].trigger").value("SCHEDULED"))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(reconciliationRunService).findRuns(captor.capture());
        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("startedAt"))
                .isNotNull()
                .extracting(Sort.Order::getDirection)
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void getReturns200AndRunWithDiscrepancies() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T10:00:00Z");
        ReconciliationRun run = ReconciliationRun.from(
                new ReconciliationReport(List.of(), List.of(accountId), List.of(paymentId)),
                ReconciliationTrigger.SCHEDULED, null, now, now);

        when(reconciliationRunService.getRun(run.getId())).thenReturn(run);

        mockMvc.perform(get("/admin/reconciliation-runs/{id}", run.getId()).with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(run.getId().toString()))
                .andExpect(jsonPath("$.trigger").value("SCHEDULED"))
                .andExpect(jsonPath("$.consistent").value(false))
                .andExpect(jsonPath("$.discrepancies.length()").value(2))
                .andExpect(jsonPath("$.discrepancies[?(@.type == 'BALANCE_MISMATCH')].reference")
                        .value(accountId.toString()))
                .andExpect(jsonPath("$.discrepancies[?(@.type == 'PAYMENT_WITHOUT_ENTRIES')].reference")
                        .value(paymentId.toString()));

        verify(reconciliationRunService).getRun(run.getId());
    }

    @Test
    void getReturnsReconciliationRunNotFoundExceptionAnd404WhenReconciliationRunNotFound()  throws Exception {
        UUID id = UUID.randomUUID();
        when(reconciliationRunService.getRun(id)).thenThrow(new ReconciliationRunNotFoundException(id));

        mockMvc.perform(get("/admin/reconciliation-runs/{id}", id).with(asAdmin()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Reconciliation run with id %s was not found".formatted(id)));
    }
}
