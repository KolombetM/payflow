package dev.kolombetm.payflow.outbox;

import dev.kolombetm.payflow.payment.Payment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public OutboxService(OutboxEventRepository outboxEventRepository,  JsonMapper jsonMapper, Clock clock) {
        this.outboxEventRepository = outboxEventRepository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Payment payment) {
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        String payload = jsonMapper.writeValueAsString(PaymentCompletedPayload.from(payment));
        outboxEventRepository.save(OutboxEvent.paymentCompleted(payment.getId(), payload, now));
    }
}
