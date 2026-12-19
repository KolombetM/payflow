package dev.kolombetm.payflow.user.admin;

import com.jayway.jsonpath.JsonPath;
import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.limits.LimitsService;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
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
    @Autowired
    JdbcTemplate jdbcTemplate;

    private AppUser user;
    private AppUser admin;
    private final String PASSWORD = "password123";

    @BeforeEach
    void setup() {
        admin = userService.createUser("user-" + UUID.randomUUID() + "@example.com", PASSWORD, UserRole.ADMIN);
        user = userService.createUser("user-" + UUID.randomUUID() + "@example.com", PASSWORD, UserRole.USER);
        jdbcTemplate.update("""
                insert into currency_limits (code, daily_limit, per_transaction_limit)
                values ('CHF', 10000, 1000)
                on conflict (code) do update
                    set daily_limit = excluded.daily_limit,
                        per_transaction_limit = excluded.per_transaction_limit
                """);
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
    void callToReconciliationReturns201WhenUserIsAdmin() throws Exception {
        mockMvc.perform(post("/admin/reconciliation-runs")
                        .header("Authorization", "Bearer " + getToken(admin)))
                .andExpect(status().isCreated());
    }

    @Test
    void callToReconciliationReturns403WhenUserIsNotAdmin() throws Exception {
        mockMvc.perform(post("/admin/reconciliation-runs")
                        .header("Authorization", "Bearer " + getToken(user)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("Access denied"));
    }

    @Test
    void getRunWithIdReturns200WithCorrectRun() throws Exception {
        String response = mockMvc.perform(post("/admin/reconciliation-runs")
                        .header("Authorization", "Bearer " + getToken(admin)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(response, "$.id").toString();

        mockMvc.perform(get("/admin/reconciliation-runs/" + id)
                        .header("Authorization", "Bearer " + getToken(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect((jsonPath("$.trigger").value("MANUAL")))
                .andExpect((jsonPath("$.triggeredBy").value(admin.getId().toString())));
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

    @Test
    void adminUpdatesLimitsAndSeesChangeInHistory() throws Exception {
        String adminToken = getToken(admin);
        String reason = "ticket-" + UUID.randomUUID();

        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 20000, "perTransactionLimit": 2000, "reason": "%s"}
                                """.formatted(reason)))
                .andExpect(status().isOk());

        String response = mockMvc.perform(get("/admin/limits/{currency}/history", "CHF")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reason").value(reason))
                .andExpect(jsonPath("$.content[0].changedBy").value(admin.getId().toString()))
                .andReturn().getResponse().getContentAsString();

        assertThat(amount(response, "$.content[0].oldDailyLimit")).isEqualByComparingTo("10000");
        assertThat(amount(response, "$.content[0].oldPerTransactionLimit")).isEqualByComparingTo("1000");
        assertThat(amount(response, "$.content[0].newDailyLimit")).isEqualByComparingTo("20000");
        assertThat(amount(response, "$.content[0].newPerTransactionLimit")).isEqualByComparingTo("2000");
    }

    private BigDecimal amount(String json, String path) {
        return new BigDecimal(JsonPath.read(json, path).toString());
    }

    @Test
    void updateReturns403ForUserAndLimitsStayUnchanged() throws Exception {
        String userToken = getToken(user);
        String adminToken = getToken(admin);

        mockMvc.perform(put("/admin/limits/{currency}", "CHF")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dailyLimit": 300, "perTransactionLimit": 30, "reason": "ticket-3"}
                                """))
                .andExpect(status().isForbidden());

        String response = mockMvc.perform(get("/admin/limits/{currency}", "CHF")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(amount(response, "$.dailyLimit")).isEqualByComparingTo("10000");
        assertThat(amount(response, "$.perTransactionLimit")).isEqualByComparingTo("1000");
    }
}
