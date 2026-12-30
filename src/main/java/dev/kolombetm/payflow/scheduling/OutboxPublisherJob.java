package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.outbox.OutboxRelay;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OutboxPublisherJob {
    private final OutboxRelay outboxRelay;

    public OutboxPublisherJob(OutboxRelay outboxRelay) {
        this.outboxRelay = outboxRelay;
    }

    @SchedulerLock(name = "OutboxPublisherJob", lockAtMostFor = "500s")
    @Scheduled(fixedDelayString = "${payflow.outbox.publish-delay}")
    void run() {
        outboxRelay.publishBatch();
    }
}
