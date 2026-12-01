package dev.kolombetm.payflow.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank String email,
        @NotBlank @Size(min = 8, max = 124) String password
) {
    @Override
    public String toString() {
        return email;
    }
}
