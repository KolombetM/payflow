package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.common.BusinessRuleException;

import java.util.UUID;

public class InvalidWebhookUrlException extends BusinessRuleException {
    public InvalidWebhookUrlException(UUID userId, String url) {
        super("Cannot register a webhook for user: " + userId.toString() + " with url: " + url);
    }
}
