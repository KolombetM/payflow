package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.idempotency.IdempotencyProperties;
import dev.kolombetm.payflow.idempotency.IdempotencyRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;

@Component
public class IdempotencyKeyCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(IdempotencyKeyCleanupJob.class);

    private final IdempotencyProperties idempotencyProperties;
    private final IdempotencyRepository idempotencyRepository;
    private final Clock clock;

    public IdempotencyKeyCleanupJob(IdempotencyProperties properties, IdempotencyRepository idempotencyRepository, Clock clock) {
        this.idempotencyProperties = properties;
        this.idempotencyRepository = idempotencyRepository;
        this.clock = clock;
    }

    @SchedulerLock(name = "IdempotencyKeyCleanupJob", lockAtMostFor = "300s", lockAtLeastFor = "10s")
    @Scheduled(cron = "0 0 * * * *")
    public void run() {
        Instant cutoff = Instant.now(clock).minus(idempotencyProperties.retention());
        int total = 0;
        int deleted;
        do {
            deleted = idempotencyRepository.deleteBatchCreatedBefore(cutoff, idempotencyProperties.cleanupBatchSize());
            total += deleted;
        } while (deleted == idempotencyProperties.cleanupBatchSize());

        log.info("Idempotency key cleanup: deleted {} keys created before {}", total, cutoff);
    }
}
