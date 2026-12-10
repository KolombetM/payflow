package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentService;
import dev.kolombetm.payflow.payment.PaymentType;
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
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminDepositController.class)
@Import(SecurityConfig.class)
public class AdminDepositControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    PaymentService paymentService;

    private RequestPostProcessor asAdmin(UUID adminId) {
        return jwt().jwt(j -> j.subject(adminId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private RequestPostProcessor asUser(UUID userId) {
        return jwt().jwt(j -> j.subject(userId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Test
    void depositReturns201WhenInitiatorIsAdmin() throws Exception {
        UUID adminId = UUID.randomUUID();
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("100.00"), PaymentType.DEPOSIT, Instant.now(), UUID.randomUUID());
        when(paymentService.createDeposit(any(), eq("key-1"), eq(adminId))).thenReturn(payment);

        mockMvc.perform(post("/admin/deposits")
                .contentType(MediaType.APPLICATION_JSON)
                .with(asAdmin(adminId))
                .header("Idempotency-Key", "key-1")
                .content("""
                        { "accountId": "%s", "amount": "%s" }
                        """.formatted(UUID.randomUUID(), "100.00")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/payments/" + payment.getId()));

        verify(paymentService).createDeposit(any(), eq("key-1"), eq(adminId));
    }

    @Test
    void depositReturns403WhenInitiatorIsUser() throws Exception {
        mockMvc.perform(post("/admin/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(asUser(UUID.randomUUID()))
                        .header("Idempotency-Key", "key-1")
                        .content("""
                        { "accountId": "%s", "amount": "%s" }
                        """.formatted(UUID.randomUUID(), "100.00")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(paymentService);
    }

    @Test
    void depositReturns401WhenInitiatorIsNotSpecified() throws Exception {
        mockMvc.perform(post("/admin/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "key-1")
                        .content("""
                        { "accountId": "%s", "amount": "%s" }
                        """.formatted(UUID.randomUUID(), "100.00")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(paymentService);
    }
}