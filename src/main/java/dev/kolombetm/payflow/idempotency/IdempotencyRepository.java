package dev.kolombetm.payflow.idempotency;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

public interface IdempotencyRepository extends Repository<IdempotencyKey, IdempotencyKeyId> {
    IdempotencyKey save(IdempotencyKey key);
    Optional<IdempotencyKey> findById(IdempotencyKeyId key);

    @Modifying
    @Transactional
    @Query(value = """
        delete from idempotency_keys
        where (user_id, key) in (
            select user_id, key from idempotency_keys
            where created_at < :cutoff
            limit :batchSize
        )
        """, nativeQuery = true)
    int deleteBatchCreatedBefore(Instant cutoff, int batchSize);
}
