package dev.kolombetm.payflow.user.auth;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
