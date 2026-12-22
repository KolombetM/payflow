package dev.kolombetm.payflow.webhook;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/webhook-endpoints")
public class WebhookEndpointController {
    private final WebhookEndpointService webhookEndpointService;

    public WebhookEndpointController(WebhookEndpointService webhookEndpointService) {
        this.webhookEndpointService = webhookEndpointService;
    }

    @PostMapping
    public ResponseEntity<WebhookEndpointCreatedResponse> createWebhookEndpoint(@RequestBody CreateWebhookEndpointRequest createWebhookEndpointRequest) {
        return null;
    }

    @GetMapping
    public List<WebhookEndpointResponse> getEndpoints(@AuthenticationPrincipal Jwt jwt) {
        return webhookEndpointService.findActive(UUID.fromString(jwt.getSubject())).stream()
                .map(WebhookEndpointResponse::from)
                .toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        webhookEndpointService.deactivate(id, UUID.fromString(jwt.getSubject()));
    }
}
