package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.UUID;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WebhookEndpointController.class)
@Import(SecurityConfig.class)
public class WebhookEndpointControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    WebhookEndpointService webhookEndpointService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    private RequestPostProcessor asUser(UUID userId) {
        return jwt().jwt(j -> j.subject(userId.toString()));
    }

    @Test
    void createWebhookEndpointReturns201WithLocationAndSecret() throws Exception {
        UUID userId = UUID.randomUUID();
        String url = "http://localhost:8080";
        WebhookEndpoint endpoint = WebhookEndpoint.register(userId, url, "secret-1", Instant.now());
        when(webhookEndpointService.register(userId, url)).thenReturn(endpoint);

        mockMvc.perform(post("/webhook-endpoints")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s"}
                                """.formatted(url)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/webhook-endpoints/" + endpoint.getId()))
                .andExpect(jsonPath("$.id").value(endpoint.getId().toString()))
                .andExpect(jsonPath("$.url").value(endpoint.getUrl()))
                .andExpect(jsonPath("$.secret").value(endpoint.getSecret()));
    }

    @Test
    void createWebhookEndpointReturns400WhenUrlIsEmptyAndServiceIsNotCalled() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/webhook-endpoints")
                        .with(asUser(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                "url":""
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(webhookEndpointService);
    }

    @Test
    void getEndpointsReturns200WithEndpointAndDoesNotRevealSecret() throws Exception {
        UUID userId = UUID.randomUUID();
        WebhookEndpoint endpoint = WebhookEndpoint.register(
                userId, "https://example.com/hooks", "whsec_test-secret",
                Instant.parse("2026-12-23T10:00:00Z"));
        when(webhookEndpointService.findActive(userId)).thenReturn(List.of(endpoint));

        mockMvc.perform(get("/webhook-endpoints").with(asUser(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(endpoint.getId().toString()))
                .andExpect(jsonPath("$[0].url").value("https://example.com/hooks"))
                .andExpect(jsonPath("$[0].secret").doesNotExist())
                .andExpect(content().string(not(containsString("whsec_test-secret"))));

    }

    @Test
    void deleteEndpointReturns204WhenEndpointIsDeleted() throws Exception {
        UUID userId = UUID.randomUUID();
        WebhookEndpoint endpoint = WebhookEndpoint.register(
                userId, "https://example.com/hooks", "whsec_test-secret",
                Instant.parse("2026-12-23T10:00:00Z"));

        mockMvc.perform(delete("/webhook-endpoints/" + endpoint.getId())
                .with(asUser(userId)))
                .andExpect(status().isNoContent());

        verify(webhookEndpointService).deactivate(endpoint.getId(), userId);
    }

    @Test
    void deleteUnknownEndpointReturns404() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID endpointId = UUID.randomUUID();
        when(webhookEndpointService.deactivate(endpointId, userId)).thenThrow(new WebhookEndpointNotFoundException(endpointId));

        mockMvc.perform(delete("/webhook-endpoints/" + endpointId)
                .with(asUser(userId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Webhook endpoint not found with id: " + endpointId));
    }

    @Test
    void webhookEndpointThrows401WhenTokenIsNotProvided() throws Exception {
        mockMvc.perform(post("/webhook-endpoints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                "url":"https://example.com/hooks"
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(webhookEndpointService);
    }
}
