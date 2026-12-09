package dev.kolombetm.payflow.user.admin;

import com.jayway.jsonpath.JsonPath;
import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentType;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class AdminIntegrationTest {
    @Autowired
    private UserService userService;
    @Autowired
    MockMvc mockMvc;

    private AppUser user;
    private AppUser admin;
    private final String PASSWORD = "password123";

    @BeforeEach
    void setup() {
        admin = userService.createUser("user-" + UUID.randomUUID() + "@example.com", PASSWORD, UserRole.ADMIN);
        user = userService.createUser("user-" + UUID.randomUUID() + "@example.com", PASSWORD, UserRole.USER);
    }

    public String getToken(AppUser user) throws Exception {
        String body = """
                {"email": "%s", "password": "%s"}
                """.formatted(user.getEmail(), PASSWORD);

        String response = mockMvc.perform(post("/auth/login").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    @Test
    void callToReconciliationAsAdminReturnsReport() throws Exception {
        mockMvc.perform(get("/admin/reconciliation")
                        .header("Authorization", "Bearer " + getToken(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void callToReconciliationAsNonAdminUserReturns403() throws Exception {
        mockMvc.perform(get("/admin/reconciliation")
                        .header("Authorization", "Bearer " + getToken(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void depositReturns201WhenInitiatorIsAdminAndTheOwnerOfAccountCanSeeBalance() throws Exception {
        String userToken = getToken(user);
        String adminToken = getToken(admin);

        String response = mockMvc.perform(post("/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                { "ownerName": "Bob", "currency": "EUR" }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String accountId = JsonPath.read(response, "$.id");

        mockMvc.perform(post("/admin/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", "key-1")
                        .content("""
                                { "accountId": "%s", "amount": "%s" }
                                """.formatted(accountId, "100.00")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accountId))
                .andExpect(jsonPath("$.balance").value(100.00));
    }

    @Test
    void depositReturns403WhenInitiatorIsUserAndBalanceNotUpdated() throws Exception {
        String userToken = getToken(user);

        String response = mockMvc.perform(post("/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                { "ownerName": "Bob", "currency": "EUR" }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String accountId = JsonPath.read(response, "$.id");

        mockMvc.perform(post("/admin/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "key-1")
                        .content("""
                                { "accountId": "%s", "amount": "%s" }
                                """.formatted(accountId, "100.00")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accountId))
                .andExpect(jsonPath("$.balance").value(0));
    }
}
