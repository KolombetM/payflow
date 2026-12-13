package dev.kolombetm.payflow.limits;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Currency;
import java.util.UUID;

@Service
public class LimitsService {
    private final CurrencyLimitsRepository currencyLimitsRepository;
    private final CurrencyLimitChangesRepository currencyLimitChangesRepository;
    private final Clock clock;

    public LimitsService(CurrencyLimitsRepository currencyLimitsRepository, CurrencyLimitChangesRepository currencyLimitChangesRepository, Clock clock) {
        this.currencyLimitsRepository = currencyLimitsRepository;
        this.currencyLimitChangesRepository = currencyLimitChangesRepository;
        this.clock = clock;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CurrencyLimit updateCurrencyLimit(Currency currency, UpdateLimitRequest updateLimitRequest, UUID adminId) {
        CurrencyLimit limit = this.currencyLimitsRepository.findByCodeForUpdate(currency)
                .orElseThrow(() -> new CurrencyLimitsNotFoundException(currency));
        if (limit.getDailyLimit().compareTo(updateLimitRequest.dailyLimit()) == 0 && limit.getPerTransactionLimit().compareTo(updateLimitRequest.perTransactionLimit()) == 0) {
            return limit;
        }
        CurrencyLimitChange currencyLimitChange = CurrencyLimitChange.create(currency, limit.getDailyLimit(), limit.getPerTransactionLimit(), updateLimitRequest.dailyLimit(), updateLimitRequest.perTransactionLimit(), adminId, Instant.now(clock).truncatedTo(ChronoUnit.MICROS), updateLimitRequest.reason());
        limit.change(updateLimitRequest.dailyLimit(), updateLimitRequest.perTransactionLimit());
        currencyLimitChangesRepository.save(currencyLimitChange);
        return limit;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public CurrencyLimit getCurrencyLimit(Currency currency) {
        return this.currencyLimitsRepository.findByCodeForUpdate(currency).orElseThrow(() -> new CurrencyLimitsNotFoundException(currency));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<CurrencyLimitChange> getHistory(Currency currency, Pageable pageable) {
        if (!currencyLimitChangesRepository.existsByCurrency(currency))
            throw new CurrencyLimitsNotFoundException(currency);
//        Guarantee the order of currency limit changes created at the same time
        Pageable stable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                pageable.getSort().and(Sort.by(Sort.Direction.DESC, "id")));

        return currencyLimitChangesRepository.findByCurrency(currency, stable);
    }
}
