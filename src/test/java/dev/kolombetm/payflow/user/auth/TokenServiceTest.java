package dev.kolombetm.payflow.user.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import dev.kolombetm.payflow.user.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class TokenServiceTest {
    private TokenService tokenService;
    private NimbusJwtDecoder decoder;

    @BeforeEach
    void setUp() {
        String secret = "test-only-secret-0123456789abcdef0123456789";
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).build();
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator();
        timestampValidator.setClock(clock);
        decoder.setJwtValidator(timestampValidator);
        tokenService = new TokenService(clock, new JwtProperties(secret, Duration.ofMinutes(15)), encoder);
    }

    @Test
    void issuedTokenIsCorrect() {
        UUID userId = UUID.randomUUID();
        String token = tokenService.issue(userId, UserRole.USER);

        Jwt jwt = decoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo(userId.toString());
        assertThat(jwt.getClaimAsString(JwtClaimNames.ISS)).isEqualTo("payflow");
        assertThat(jwt.getIssuedAt()).isEqualTo(Instant.parse("2026-12-03T10:00:00Z"));
        assertThat(jwt.getExpiresAt()).isEqualTo(Instant.parse("2026-12-03T10:15:00Z"));
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
    }

    @Test
    void exceptionIsThrownWhenTokenIsInvalid() {
        UUID userId = UUID.randomUUID();
        String token = tokenService.issue(userId, UserRole.USER);

        SecretKey otherKey = new SecretKeySpec("another-secret-0123456789abcdef0123456789".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtDecoder otherDecoder = NimbusJwtDecoder.withSecretKey(otherKey).build();

        assertThatThrownBy(() -> otherDecoder.decode(token)).isInstanceOf(JwtException.class);
    }
}
