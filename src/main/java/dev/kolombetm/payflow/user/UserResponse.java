package dev.kolombetm.payflow.user;

import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        UserRole role
) {
    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole());
    }
}
