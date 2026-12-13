package dev.kolombetm.payflow.limits;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.Currency;
import java.util.UUID;

public interface CurrencyLimitChangesRepository extends Repository<CurrencyLimitChange, UUID> {
    Page<CurrencyLimitChange> findByCurrency(Currency currency, Pageable pageable);
    CurrencyLimitChange save(CurrencyLimitChange currencyLimitChange);
    boolean existsByCurrency(Currency currency);
}
