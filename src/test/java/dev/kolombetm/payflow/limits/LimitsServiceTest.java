package dev.kolombetm.payflow.limits;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@WithMockUser(roles = "ADMIN")
public class LimitsServiceTest {
    private static final Currency CHF = Currency.getInstance("CHF");
    private static final Currency JPY = Currency.getInstance("JPY");

    @Autowired
    LimitsService limitsService;
    @Autowired
    CurrencyLimitsRepository currencyLimitsRepository;
    @Autowired
    CurrencyLimitChangesRepository changesRepository;
    @Autowired
    UserService userService;
    @Autowired
    JdbcTemplate jdbcTemplate;

    private AppUser admin;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("""
                insert into currency_limits (code, daily_limit, per_transaction_limit)
                values ('CHF', 10000, 1000)
                on conflict (code) do update
                    set daily_limit = excluded.daily_limit,
                        per_transaction_limit = excluded.per_transaction_limit
                """);
        admin = userService.createUser("admin-" + UUID.randomUUID() + "@example.com", "password123", UserRole.ADMIN);
    }

    private long historyCount() {
        return jdbcTemplate.queryForObject(
                "select count(*) from currency_limit_changes where currency = 'CHF'", Long.class);
    }

    private CurrencyLimit reloadChf() {
        return currencyLimitsRepository.findByCode(CHF).orElseThrow();
    }

    @Test
    void updateChangesLimitsAndRecordsHistory() {
        long before = historyCount();
        String reason = "test-" + UUID.randomUUID();

        limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("20000"), new BigDecimal("2000"), reason), admin.getId());

        CurrencyLimit saved = reloadChf();
        assertThat(saved.getDailyLimit()).isEqualByComparingTo("20000");
        assertThat(saved.getPerTransactionLimit()).isEqualByComparingTo("2000");

        assertThat(historyCount()).isEqualTo(before + 1);

        CurrencyLimitChange change = changesRepository
                .findByCurrency(CHF, PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "changedAt")))
                .getContent().getFirst();
        assertThat(change.getReason()).isEqualTo(reason);
        assertThat(change.getOldDailyLimit()).isEqualByComparingTo("10000");
        assertThat(change.getOldPerTransactionLimit()).isEqualByComparingTo("1000");
        assertThat(change.getNewDailyLimit()).isEqualByComparingTo("20000");
        assertThat(change.getNewPerTransactionLimit()).isEqualByComparingTo("2000");
        assertThat(change.getChangedBy()).isEqualTo(admin.getId());
    }

    @Test
    void updateWithSameValuesDoesNotRecordHistory() {
        long before = historyCount();

        limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("10000.00"), new BigDecimal("1000"), "same"), admin.getId());

        assertThat(historyCount()).isEqualTo(before);
    }

    @Test
    void updateRejectsPerTransactionAboveDailyAndChangesNothing() {
        long before = historyCount();

        assertThatThrownBy(() -> limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("5000"), new BigDecimal("6000"), "bad"), admin.getId()))
                .isInstanceOf(InvalidLimitsException.class);

        CurrencyLimit saved = reloadChf();
        assertThat(saved.getDailyLimit()).isEqualByComparingTo("10000");
        assertThat(saved.getPerTransactionLimit()).isEqualByComparingTo("1000");
        assertThat(historyCount()).isEqualTo(before);
    }

    @Test
    void updateUnknownCurrencyThrowsNotFound() {
        assertThatThrownBy(() -> limitsService.updateCurrencyLimit(Currency.getInstance("USD"),
                new UpdateLimitRequest(new BigDecimal("20000"), new BigDecimal("2000"), "x"), admin.getId()))
                .isInstanceOf(CurrencyLimitsNotFoundException.class);
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCannotUpdateLimits() {
        assertThatThrownBy(() -> limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("20000"), new BigDecimal("2000"), "x"), admin.getId()))
                .isInstanceOf(AuthorizationDeniedException.class);

        assertThat(reloadChf().getDailyLimit()).isEqualByComparingTo("10000");
    }

    @Test
    void historyCannotBeUpdated() {
        limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("20000"), new BigDecimal("2000"), "original"), admin.getId());

        assertThatThrownBy(() ->
                jdbcTemplate.update("update currency_limit_changes set reason = 'x' where currency = 'CHF'"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("currency_limit_changes is append-only");
    }

    @Test
    void historyCannotBeDeleted() {
        limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("20000"), new BigDecimal("2000"), "original"), admin.getId());

        assertThatThrownBy(() ->
                jdbcTemplate.update("delete from currency_limit_changes where currency = 'CHF'"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("currency_limit_changes is append-only");
    }

    @Test
    void getCurrencyLimitForExistingCurrencyReturnsCorrectly() {
        CurrencyLimit limit = limitsService.getCurrencyLimit(CHF);

        assertThat(limit.getDailyLimit()).isEqualByComparingTo("10000");
        assertThat(limit.getPerTransactionLimit()).isEqualByComparingTo("1000");
    }

    @Test
    void getCurrencyLimitForUnexistingCurrencyReturnsCurrencyNotFoundException() {
        assertThatThrownBy(() ->{
            limitsService.getCurrencyLimit(Currency.getInstance("USD"));
        })
                .isInstanceOf(CurrencyLimitsNotFoundException.class);
    }

    @Test
    void getCurrencyLimitHistoryWhenThereIsNoHistoryReturnsEmptyPage() {
        jdbcTemplate.update("""
                insert into currency_limits (code, daily_limit, per_transaction_limit)
                values ('JPY', 10000, 1000)
                on conflict do nothing
                """);

        Page<CurrencyLimitChange> history = limitsService.getHistory(JPY, PageRequest.of(0, 20));

        assertThat(history.getContent()).isEmpty();
        assertThat(history.getTotalElements()).isZero();
    }

    @Test
    void historyReturnsNewestChangeFirst() {
        Pageable newestFirst = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "changedAt"));
        long before = limitsService.getHistory(CHF, newestFirst).getTotalElements();

        String firstReason = "first-" + UUID.randomUUID();
        String secondReason = "second-" + UUID.randomUUID();

        limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("20000"), new BigDecimal("2000"), firstReason), admin.getId());
        limitsService.updateCurrencyLimit(CHF,
                new UpdateLimitRequest(new BigDecimal("30000"), new BigDecimal("3000"), secondReason), admin.getId());

        Page<CurrencyLimitChange> history = limitsService.getHistory(CHF, newestFirst);

        assertThat(history.getTotalElements()).isEqualTo(before + 2);
        assertThat(history.getContent().getFirst().getReason()).isEqualTo(secondReason);
        assertThat(history.getContent().get(1).getReason()).isEqualTo(firstReason);
    }

    @Test
    void getHistoryOfUnexistedCurrencyReturnsCurrencyLimitsNotFoundException() {
        assertThatThrownBy(() -> limitsService.getHistory(Currency.getInstance("USD"), PageRequest.of(0, 20)))
                .isInstanceOf(CurrencyLimitsNotFoundException.class);
    }
}
