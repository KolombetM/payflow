package dev.kolombetm.payflow.user.admin;

import com.jayway.jsonpath.JsonPath;
import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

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
    public void setup() {
        admin = userService.createUser("user-" + UUID.randomUUID() + "@example.com", PASSWORD, UserRole.ADMIN);
        user = userService.createUser("user-" + UUID.randomUUID() + "@example.com", PASSWORD, UserRole.USER);
    }

    @Test
    public void callToReconciliationAsAdminReturnsReport() throws Exception {
        String body = """
            {"email": "%s", "password": "%s"}
            """.formatted(admin.getEmail(), PASSWORD);

        String response = mockMvc.perform(post("/auth/login").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(response, "$.accessToken");

        mockMvc.perform(get("/admin/reconciliation")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    public void callToReconciliationAsNonAdminUserReturns403() throws Exception {
        String body = """
            {"email": "%s", "password": "%s"}
            """.formatted(user.getEmail(), PASSWORD);

        String response = mockMvc.perform(post("/auth/login").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(response, "$.accessToken");

        mockMvc.perform(get("/admin/reconciliation")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
