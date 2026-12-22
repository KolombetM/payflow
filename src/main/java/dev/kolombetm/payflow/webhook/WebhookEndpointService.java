package dev.kolombetm.payflow.webhook;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class WebhookEndpointService {
    private static final String SECRET_PREFIX = "whsec_";
    private static final int SECRET_BYTES = 32;
    private final Clock clock;
    private final WebhookEndpointRepository webhookEndpointRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    public WebhookEndpointService(Clock clock, WebhookEndpointRepository webhookEndpointRepository) {
        this.clock = clock;
        this.webhookEndpointRepository = webhookEndpointRepository;
    }

    @Transactional
    public WebhookEndpoint register(UUID ownerId, String url) {
        URI uri = URI.create(url);
        if ((!uri.getScheme().equals("http") && !uri.getScheme().equals("https")) || uri.getHost().isEmpty()) {
            throw new InvalidWebhookUrlException(ownerId, url);
        }

        WebhookEndpoint endpoint = WebhookEndpoint.register(ownerId, url, generateSecret(), Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
        return webhookEndpointRepository.save(endpoint);
    }

    @Transactional(readOnly = true)
    public List<WebhookEndpoint> findActive(UUID ownerId) {
        return webhookEndpointRepository.findByOwnerIdAndActiveTrue(ownerId);
    }

    @Transactional
    public WebhookEndpoint deactivate(UUID id, UUID ownerId) {
        WebhookEndpoint event = webhookEndpointRepository.findByIdAndOwnerIdAndActiveTrue(id, ownerId).orElseThrow(() ->
            new WebhookEndpointNotFoundException(id, ownerId)
        );

        return event.deactivate();
    }

    private String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTES];
        secureRandom.nextBytes(bytes);
        return SECRET_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
