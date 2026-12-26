package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.outbox.EventType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Component
public class WebhookSender {
    private final RestClient restClient;
    private final WebhookSigner webhookSigner;
    private final WebhookProperties webhookProperties;
    private final Clock clock;

    public WebhookSender(RestClient restClient, WebhookSigner webhookSigner, WebhookProperties webhookProperties, Clock clock) {
        this.restClient = restClient;
        this.webhookSigner = webhookSigner;
        this.webhookProperties = webhookProperties;
        this.clock = clock;
    }

    WebhookSendResult send(String url, String secret, UUID eventId, EventType eventType, String payload) {
        if (!webhookProperties.allowPrivateAddresses()) {
            String problem = findAddressProblem(url);
            if (problem != null) {
                return WebhookSendResult.failure(problem);
            }
        }

        long timestamp = Instant.now(clock).getEpochSecond();
        String signature = webhookSigner.sign(secret, timestamp, payload);

        try {
            Integer status = restClient.post()
                    .uri(URI.create(url))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("PayFlow-Event-Id", eventId.toString())
                    .header("PayFlow-Event-Type", eventType.name())
                    .header("PayFlow-Signature", signature)
                    .header(HttpHeaders.USER_AGENT, "PayFlow-Webhooks/1.0")
                    .body(payload)
                    .exchange((request, response) -> response.getStatusCode().value());
            return WebhookSendResult.fromStatus(status);
        } catch (RestClientException ex) {
            return WebhookSendResult.failure(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private String findAddressProblem(String url) {
        String host = URI.create(url).getHost();

        InetAddress[] addresses;
        try {
           addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException ex) {
            return "Unknown host: " + host;
        }

        for (InetAddress address : addresses) {
            if (isPrivateOrLocal(address)) {
                return "Private or local address is not permitted: " + host;
            }
        }
        return null;
    }

    private boolean isPrivateOrLocal(InetAddress address) {
        return address.isLoopbackAddress()
                || address.isSiteLocalAddress()
                || address.isLinkLocalAddress()
                || address.isAnyLocalAddress()
                || address.isMulticastAddress()
                || isUniqueLocalIpv6(address);
    }

    private boolean isUniqueLocalIpv6(InetAddress address) {
        return address instanceof Inet6Address
                && (address.getAddress()[0] & 0xfe) == 0xfc;
    }

}
