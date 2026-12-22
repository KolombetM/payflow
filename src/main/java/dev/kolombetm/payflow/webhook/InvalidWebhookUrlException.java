package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.common.BusinessRuleException;

public class InvalidWebhookUrlException extends BusinessRuleException {
    public InvalidWebhookUrlException(String url) {
        super("Webhook URL must be an absolute http or https URL: " + url);
    }
}
