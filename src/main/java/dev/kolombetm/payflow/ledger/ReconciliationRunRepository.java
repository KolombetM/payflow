package dev.kolombetm.payflow.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

public interface ReconciliationRunRepository extends Repository<ReconciliationRunEntry, UUID> {
    ReconciliationRunEntry save(ReconciliationRunEntry run);
    Optional<ReconciliationRunEntry> findById(UUID id);
    Page<ReconciliationRunEntry> findAll(Pageable pageable);
}
