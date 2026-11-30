package dev.kolombetm.payflow.account;

import dev.kolombetm.payflow.limits.CurrencyLimitsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Currency;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {
    @Mock
    AccountRepository accountRepository;
    @Mock
    CurrencyLimitsRepository currencyLimitsRepository;

    AccountService accountService;

    private final Currency CURRENCY = Currency.getInstance("EUR");

    @BeforeEach
    void setUp() {
        accountService = new AccountService(accountRepository, currencyLimitsRepository);
    }

    @Test
    void limitsDoNotExistThrowsException() {
        when(currencyLimitsRepository.existsByCode(CURRENCY)).thenReturn(false);

        assertThatThrownBy(() -> {
            accountService.createAccount(new CreateAccountRequest("Bob", CURRENCY));
        }).isInstanceOf(UnsupportedCurrencyException.class);

        verify(accountRepository, never()).save(any());
    }

    @Test
    void externalAccountDoesNotExistThrowsException() {
        when(currencyLimitsRepository.existsByCode(CURRENCY)).thenReturn(true);
        when(accountRepository.existsByTypeAndCurrency(AccountType.EXTERNAL, CURRENCY)).thenReturn(false);

        assertThatThrownBy(() -> {
            accountService.createAccount(new CreateAccountRequest("Bob", CURRENCY));
        }).isInstanceOf(UnsupportedCurrencyException.class);

        verify(accountRepository, never()).save(any());
    }

    @Test
    void createAccountWhenLimitAndExternalAccountExist() {
        when(currencyLimitsRepository.existsByCode(CURRENCY)).thenReturn(true);
        when(accountRepository.existsByTypeAndCurrency(AccountType.EXTERNAL, CURRENCY)).thenReturn(true);
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Account account = accountService.createAccount(new CreateAccountRequest("Bob", CURRENCY));

        verify(accountRepository).save(account);
        assertThat(account.getOwnerName()).isEqualTo("Bob");
        assertThat(account.getCurrency()).isEqualTo(CURRENCY);
    }
}
