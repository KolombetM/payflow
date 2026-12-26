package dev.kolombetm.payflow.webhook;

public record WebhookSendResult(
        boolean success,
        Integer statusCode,
        String error
) {
    public static WebhookSendResult fromStatus(int statusCode) {
        if (statusCode >= 200 && statusCode < 300) {
            return new WebhookSendResult(true, statusCode, null);
        }
        return new WebhookSendResult(false, statusCode, "HTTP " + statusCode);
    }

    public static WebhookSendResult failure(String error) {
        return new WebhookSendResult(false, null, error);
    }
}
