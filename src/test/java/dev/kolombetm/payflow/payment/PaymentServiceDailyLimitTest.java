package dev.kolombetm.payflow.payment;

import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.limits.CurrencyLimit;
import dev.kolombetm.payflow.limits.CurrencyLimitsRepository;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import dev.kolombetm.payflow.TestcontainersConfiguration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
@Import(TestcontainersConfiguration.class)
public class PaymentServiceDailyLimitTest {
    @Autowired
    private CurrencyLimitsRepository currencyLimitsRepository;
    @Autowired
    private AccountService accountService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    UserService userService;

    @Autowired
    private MutableClock clock;

    private Account fromAccount;
    private Account toAccount;
    private AppUser user;

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        public MutableClock mutableClock(){
            return new MutableClock(Instant.parse("2026-11-14T10:00:00Z"), ZoneOffset.UTC);
        }
    }


    @BeforeEach
    void setUp() {
        clock.setInstant(Instant.parse("2026-11-14T10:00:00Z"));
        jdbcTemplate.update("update currency_limits set daily_limit = 2500, per_transaction_limit = 1000 where code = 'EUR'");
        user = userService.createUser("test@email" + UUID.randomUUID() + ".com", "password123", UserRole.USER);
        AppUser admin = userService.createUser("test@email" + UUID.randomUUID() + ".com", "password123", UserRole.ADMIN);
        CurrencyLimit limits = currencyLimitsRepository.findByCode(Currency.getInstance("EUR")).orElseThrow(IllegalStateException::new);
        fromAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Bob", limits.getCode()));
        toAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Rick", limits.getCode()));
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("5000")), UUID.randomUUID().toString(), admin.getId());
    }

    @AfterEach
    void undoChanges() {
        jdbcTemplate.update("update currency_limits set daily_limit = 10000, per_transaction_limit = 1000 where code = 'EUR'");
    }


    @Test
    void paymentUpToExactlyTheDailyLimitIsAllowed() {
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("500")), UUID.randomUUID().toString(), user.getId());

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void paymentOverTheDailyLimitIsDeclined() {
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        assertThatThrownBy(() ->
            paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId())
        )
        .isInstanceOf(DailyLimitExceededException.class);
    }

    @Test
    void limitResetsAtMidnightUtc() {
        clock.setInstant(Instant.parse("2026-11-14T23:59:59Z"));

        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());

        clock.setInstant(Instant.parse("2026-11-15T00:00:00Z"));
        Payment payment = paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void paymentMadeExactlyAtMidnightCountsTowardsThatDay() {
        clock.setInstant(Instant.parse("2026-11-15T00:00:00Z"));

        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());

        clock.setInstant(Instant.parse("2026-11-15T12:00:00Z"));
        assertThatThrownBy(() ->
            paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId())
        )
        .isInstanceOf(DailyLimitExceededException.class);
    }

}
