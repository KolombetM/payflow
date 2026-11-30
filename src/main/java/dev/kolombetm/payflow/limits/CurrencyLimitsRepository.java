package dev.kolombetm.payflow.limits;

import org.springframework.data.repository.Repository;

import java.util.Currency;
import java.util.Optional;

public interface CurrencyLimitsRepository extends Repository<CurrencyLimit, Currency> {
    Optional<CurrencyLimit> findByCode(Currency code);

    Boolean existsByCode(Currency code);
}
