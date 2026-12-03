package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.user.UserRole;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TokenService {
    private final Clock clock;
    private final JwtProperties jwtProperties;
    private final JwtEncoder jwtEncoder;

    public TokenService(Clock clock, JwtProperties jwtProperties, JwtEncoder jwtEncoder) {
        this.clock = clock;
        this.jwtProperties = jwtProperties;
        this.jwtEncoder = jwtEncoder;
    }
    public String issue(UUID userId, UserRole role) {
        Instant now = Instant.now(clock);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("payflow")
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(jwtProperties.ttl()))
                .claim("roles", List.of(role.name()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
