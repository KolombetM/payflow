package dev.kolombetm.payflow.limits;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record UpdateLimitRequest(
        @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal dailyLimit,
        @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal perTransactionLimit,
        @NotBlank @Size(max = 500) String reason
) {
}
