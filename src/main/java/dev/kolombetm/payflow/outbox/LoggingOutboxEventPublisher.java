package dev.kolombetm.payflow.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class LoggingOutboxEventPublisher implements OutboxEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(LoggingOutboxEventPublisher.class);

    @Override
    public void publish(OutboxEvent event) {
        log.info("Outbox event {} published: {} for {} {}, payload={}",
                event.getId(), event.getEventType(),
                event.getAggregateType(), event.getAggregateId(),
                event.getPayload());
    }
}