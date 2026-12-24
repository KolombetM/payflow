package dev.kolombetm.payflow.account;

import dev.kolombetm.payflow.limits.CurrencyLimitsRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class AccountService {
    private final AccountRepository accountRepository;
    private final CurrencyLimitsRepository currencyLimitsRepository;

    public AccountService(AccountRepository accountRepository, CurrencyLimitsRepository currencyLimitsRepository) {
        this.accountRepository = accountRepository;
        this.currencyLimitsRepository = currencyLimitsRepository;
    }

    @Transactional
    public Account createAccount(UUID ownerId, CreateAccountRequest request) {
        if (!currencyLimitsRepository.existsByCode(request.currency()) || !accountRepository.existsByTypeAndCurrency(AccountType.EXTERNAL, request.currency())) {
            throw new UnsupportedCurrencyException(request.currency());
        }
        var account = new Account(ownerId, request.ownerName(), request.currency());
        return accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public Optional<Account> findById(UUID id) {
        return accountRepository.findById(id);
    }

    public Account getById(UUID id) {
        return findById(id).orElseThrow(() -> new AccountNotFoundException(id));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Account getByIdForUpdate(UUID id) {
        return accountRepository.findByIdForUpdate(id).orElseThrow(() -> new AccountNotFoundException(id));
    }

    @Transactional
    public Account deposit(UUID accountId, BigDecimal amount) {
        var account = getByIdForUpdate(accountId);
        account.setBalance(account.getBalance().add(amount));
        return account;
    }

    @Transactional
    public Account withdraw(UUID accountId, BigDecimal amount) {
        var account = getByIdForUpdate(accountId);
        if (account.getType() == AccountType.CUSTOMER && account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(accountId, amount, account.getCurrency());
        }
        account.setBalance(account.getBalance().subtract(amount));
        return account;
    }

    @Transactional(readOnly = true)
    public Currency getCurrency(UUID accountId) {
        return accountRepository.findCurrencyById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    @Transactional(readOnly = true)
    public UUID getExternalAccountId(Currency currency) {
        return accountRepository.findIdByTypeAndCurrency(AccountType.EXTERNAL, currency).orElseThrow(() -> new IllegalStateException("No EXTERNAL account configured for currency " + currency));
    }

    @Transactional(readOnly = true)
    public Account getOwnedAccount(UUID accountId, UUID ownerId) {
        return accountRepository.findByIdAndOwnerId(accountId, ownerId).orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    @Transactional(readOnly = true)
    public Page<Account> findOwnedAccounts(UUID ownerId, Pageable pageable) {
        return accountRepository.findByOwnerId(ownerId, pageable);
    }

    @Transactional(readOnly = true)
    public boolean isOwner(UUID accountId, UUID ownerId) {
        return accountRepository.existsByIdAndOwnerId(accountId, ownerId);
    }

    @Transactional(readOnly = true)
    public List<UUID> findOwnerIds(Collection<UUID> accountIds) {
        return accountRepository.findOwnerIds(accountIds);
    }
}
