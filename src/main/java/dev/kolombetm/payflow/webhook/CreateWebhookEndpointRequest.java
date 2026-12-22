package dev.kolombetm.payflow.webhook;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateWebhookEndpointRequest(
        @NotBlank @Size(max = 2048) String url
) {
}
