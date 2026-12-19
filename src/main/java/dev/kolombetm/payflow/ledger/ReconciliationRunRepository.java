package dev.kolombetm.payflow.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

public interface ReconciliationRunRepository extends Repository<ReconciliationRun, UUID> {
    ReconciliationRun save(ReconciliationRun run);

    @EntityGraph(attributePaths = "discrepancies")
    Optional<ReconciliationRun> findById(UUID id);

    Page<ReconciliationRun> findAll(Pageable pageable);
}
