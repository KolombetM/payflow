package dev.kolombetm.payflow.outbox;

import org.springframework.stereotype.Component;

@Component
public interface OutboxEventPublisher {
    void publish(OutboxEvent event);
}
