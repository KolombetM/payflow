package dev.kolombetm.payflow.account;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(UUID id);

    @Query("select a.currency from Account a where a.id = :id")
    Optional<Currency> findCurrencyById(UUID id);

    @Query("select a.id from Account a where a.type = :type and a.currency = :currency")
    Optional<UUID> findIdByTypeAndCurrency(AccountType type, Currency currency);

    Optional<Account> findByIdAndOwnerId(UUID id, UUID ownerId);

    Page<Account> findByOwnerId(UUID ownerId, Pageable pageable);

    boolean existsByTypeAndCurrency(AccountType type, Currency currency);

    boolean existsByIdAndOwnerId(UUID id, UUID ownerId);

    @Query("select distinct a.ownerId from Account a where a.id in :ids and a.ownerId is not null")
    List<UUID> findOwnerIds(@Param("ids") Collection<UUID> ids);
}
