package dev.kolombetm.payflow.security;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.user.auth.JwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class SecurityIntegrationTest {
    @Autowired
    MockMvc mockMvc;
    @Autowired
    JwtProperties jwtProperties;

    private static final String PROTECTED_URL = "/accounts/" + UUID.randomUUID();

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

    private String mintToken(String secret, String issuer, Instant issuedAt, Duration ttl) {
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(UUID.randomUUID().toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(ttl))
                .claim("roles", List.of("USER"))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void protectedEndpointReturns404WhenTokenIsGeneratedFromLoginFlow() throws Exception {
        String token = registerAndLogin();
        mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void protectedEndpointReturns404WhenTokenIsValid() throws Exception {
        String token = mintToken(jwtProperties.secret(), "payflow", Instant.now(), Duration.ofMinutes(15));
        mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void protectedEndpointReturns401WhenTokenIsNotPresented() throws Exception {
        mockMvc.perform(get(PROTECTED_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Authentication required"));
    }

    @Test
    void protectedEndpointReturns401WhenTokenIsInvalid() throws Exception {
        mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate", containsString("invalid_token")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Invalid or expired access token"));
    }

    @Test
    void protectedEndpointReturns401WhenTokenIsSignedWithTheWrongKey() throws Exception {
        String token = mintToken("another-secret-0123456789abcdef0123456789", "payflow", Instant.now(), Duration.ofMinutes(15));
        mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired access token"));
    }

    @Test
    void protectedEndpointReturns401WhenTokenExpired() throws Exception {
        String token = mintToken(jwtProperties.secret(), "payflow",
                Instant.now().minus(Duration.ofHours(2)), Duration.ofHours(1));
        mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired access token"));
    }

    @Test
    void protectedEndpointReturns401WhenIssuerIsWrong() throws Exception {
        String token = mintToken(jwtProperties.secret(), "someone-else", Instant.now(), Duration.ofMinutes(15));
        mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired access token"));
    }

    @Test
    void actuatorConfigpropsIsForbiddenForUser() throws Exception {
        String token = registerAndLogin();

        mockMvc.perform(get("/actuator/configprops").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString(jwtProperties.secret()))));
    }

    @Test
    void actuatorHealthIsOpenWithoutToken() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
