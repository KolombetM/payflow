package dev.kolombetm.payflow.outbox;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class OutboxRelay {
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxProperties outboxProperties;
    private final Clock clock;
    private final OutboxEventPublisher outboxEventPublisher;

    public OutboxRelay(OutboxEventRepository outboxEventRepository,  OutboxProperties outboxProperties, Clock clock, OutboxEventPublisher outboxEventPublisher) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxProperties = outboxProperties;
        this.clock = clock;
        this.outboxEventPublisher = outboxEventPublisher;
    }

    @Transactional
    public int publishBatch() {
        List<OutboxEvent> batch = outboxEventRepository.findUnpublishedForUpdate(outboxProperties.batchSize());
        for (OutboxEvent event : batch) {
            outboxEventPublisher.publish(event);
            event.markPublished(Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
        }

        return batch.size();
    }
}
