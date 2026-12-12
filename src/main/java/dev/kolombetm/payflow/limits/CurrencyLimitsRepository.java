package dev.kolombetm.payflow.limits;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.Currency;
import java.util.Optional;

public interface CurrencyLimitsRepository extends Repository<CurrencyLimit, Currency> {
    Optional<CurrencyLimit> findByCode(Currency code);

    boolean existsByCode(Currency code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from CurrencyLimit l where l.code = :code")
    CurrencyLimit findByCodeForUpdate(Currency code);

    CurrencyLimit save(CurrencyLimit currencyLimit);
}
