package dev.kolombetm.payflow.security;

import com.jayway.jsonpath.JsonPath;
import dev.kolombetm.payflow.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public class OwnershipIntegrationTest {
    @Autowired
    MockMvc mockMvc;

    private String tokenA;
    private String tokenB;
    private String accountA;
    private String accountB;
    private String depositA;
    private String depositB;

    private RequestPostProcessor asUser(UUID userId) {
        return jwt().jwt(j -> j.subject(userId.toString()));
    }

    private String registerAndLogin() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        String body = """
                {"email": "%s", "password": "password123"}
                """.formatted(email);

        mockMvc.perform(post("/auth/register").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(post("/auth/login").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(response, "$.accessToken");
    }

    private String createAccount(String token, String ownerName) throws Exception {
        String response = mockMvc.perform(post("/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"ownerName": "%s", "currency": "EUR"}
                                """.formatted(ownerName)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String deposit(String token, String accountId, String amount) throws Exception {
        String response = mockMvc.perform(post("/payments/deposits")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"accountId": "%s", "amount": %s}
                                """.formatted(accountId, amount)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private BigDecimal getBalance(String token, String accountId) throws Exception {
        String response = mockMvc.perform(get("/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(JsonPath.read(response, "$.balance").toString());
    }

    @BeforeEach
    public void setup() throws Exception {
        tokenA = registerAndLogin();
        tokenB = registerAndLogin();
        accountA = createAccount(tokenA, "Alice");
        accountB = createAccount(tokenB, "Bob");
        depositA = deposit(tokenA, accountA, "500");
        depositB = deposit(tokenB, accountB, "500");
    }

    @Test
    void accountEndpointReturn404WhenAccountIsRequestsNotByOwner() throws Exception {
        mockMvc.perform(get("/accounts/" + accountA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    void accountEndpointReturn404WhenPaymentsRequestedByAccountThatIsNotPartOfThePayment() throws Exception {
        mockMvc.perform(get("/accounts/{id}/payments", accountA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    void paymentCreationReturns404IfInitiatorIsNotFromAccountOfThePayment() throws Exception {
        mockMvc.perform(post("/payments")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(accountA, accountB)))
                .andExpect(status().isNotFound());

        String response = mockMvc.perform(get("/accounts/{id}", accountA)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        BigDecimal balance = new BigDecimal(JsonPath.read(response, "$.balance").toString());
        assertThat(balance).isEqualByComparingTo("500");

    }

    @Test
    void paymentsDepositReturns404WhenInitiatorIsNotTheOwnerOfReceiverAccount() throws Exception {
        mockMvc.perform(post("/payments/deposits")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"accountId": "%s", "amount": %s}
                                """.formatted(accountA, new BigDecimal("500.00"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void getPaymentReturns404WhenPaymentIsRequestedByUserThatIsNotPartOfThePayment() throws Exception {
        mockMvc.perform(get("/payments/{id}", depositA)
                .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    void createPaymentReturns201WhenPaymentInitiatorIsTheOwnerOfFromAccount() throws Exception {
        mockMvc.perform(post("/payments")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(accountB, accountA)))
                .andExpect(status().isCreated());
    }

    @Test
    void getPaymentReturn200WhenPaymentIsRequestedByUserThatIsPaetOfThePayment() throws Exception {
        mockMvc.perform(get("/payments/{id}", depositA)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());
    }

    @Test
    void paymentCreatedWithCorrectIdempotencyKeyWhenTwoUsersUseTheSameKeyString() throws Exception {
        String idempotencyKey = "Same-key-for-both-users";
        BigDecimal balanceA = getBalance(tokenA, accountA);
        BigDecimal balanceB = getBalance(tokenB, accountB);

        String responseA = mockMvc.perform(post("/payments")
                        .header("Authorization", "Bearer " + tokenA)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 50.00 }
                                """.formatted(accountA, accountB)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String responseB = mockMvc.perform(post("/payments")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fromAccountId": "%s", "toAccountId": "%s", "amount": 70.00 }
                                """.formatted(accountB, accountA)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String responseAId = JsonPath.read(responseA, "$.id");
        String responseBId = JsonPath.read(responseB, "$.id");
        assertThat(responseAId).isNotEqualTo(responseBId);

        BigDecimal newBalanceA = getBalance(tokenA, accountA);
        BigDecimal newBalanceB = getBalance(tokenB, accountB);
        assertThat(newBalanceA).isEqualByComparingTo(balanceA.add(new BigDecimal("20.00")));
        assertThat(newBalanceB).isEqualByComparingTo(balanceA.subtract(new BigDecimal("20.00")));

    }
}
