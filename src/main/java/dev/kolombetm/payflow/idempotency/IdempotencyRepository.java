package dev.kolombetm.payflow.idempotency;

import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface IdempotencyRepository extends Repository<IdempotencyKey, IdempotencyKeyId> {
    IdempotencyKey save(IdempotencyKey key);
    Optional<IdempotencyKey> findById(IdempotencyKeyId key);
}
