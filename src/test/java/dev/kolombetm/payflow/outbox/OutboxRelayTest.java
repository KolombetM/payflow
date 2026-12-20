package dev.kolombetm.payflow.outbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {
    @Mock
    OutboxEventRepository outboxEventRepository;
    @Mock OutboxEventPublisher publisher;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void failedPublishLeavesEventUnpublished() {
        OutboxRelay relay = new OutboxRelay(outboxEventRepository, new OutboxProperties(100), clock, publisher);
        OutboxEvent event = OutboxEvent.paymentCompleted(UUID.randomUUID(), "{}", clock.instant());

        when(outboxEventRepository.findUnpublishedForUpdate(100)).thenReturn(List.of(event));
        doThrow(new RuntimeException("receiver is down")).when(publisher).publish(event);

        assertThatThrownBy(relay::publishBatch).isInstanceOf(RuntimeException.class);
        assertThat(event.getPublishedAt()).isNull();
    }
}
