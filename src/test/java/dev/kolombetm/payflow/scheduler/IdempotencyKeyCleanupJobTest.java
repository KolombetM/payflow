package dev.kolombetm.payflow.scheduler;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.idempotency.IdempotencyKeyId;
import dev.kolombetm.payflow.idempotency.IdempotencyProperties;
import dev.kolombetm.payflow.idempotency.IdempotencyRepository;
import dev.kolombetm.payflow.payment.CreateDepositRequest;
import dev.kolombetm.payflow.payment.PaymentService;
import dev.kolombetm.payflow.scheduling.IdempotencyKeyCleanupJob;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@WithMockUser(roles = "ADMIN")
public class IdempotencyKeyCleanupJobTest {
    @Autowired
    IdempotencyKeyCleanupJob job;
    @Autowired
    IdempotencyRepository idempotencyRepository;
    @Autowired
    PaymentService paymentService;
    @Autowired
    UserService userService;
    @Autowired
    AccountService accountService;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    Clock clock;

    private AppUser admin;
    private UUID accountId;

    @BeforeEach
    void setUp() {
        admin = userService.createUser("admin-" + UUID.randomUUID() + "@example.com", "password123", UserRole.ADMIN);
        AppUser owner = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);
        accountId = accountService.createAccount(owner.getId(),
                new CreateAccountRequest("Bob", Currency.getInstance("EUR"))).getId();
    }

    private String createKey() {
        String key = "cleanup-" + UUID.randomUUID();
        paymentService.createDeposit(new CreateDepositRequest(accountId, new BigDecimal("1")), key, admin.getId());
        return key;
    }

    private void makeOlder(String key, Duration age) {
        jdbcTemplate.update("update idempotency_keys set created_at = ? where user_id = ? and key = ?",
                Timestamp.from(Instant.now().minus(age)), admin.getId(), key);
    }

    private boolean exists(String key) {
        return idempotencyRepository.findById(new IdempotencyKeyId(admin.getId(), key)).isPresent();
    }

    @Test
    void deletesOnlyKeysOlderThanRetention() {
        String oldKey = createKey();
        String freshKey = createKey();
        makeOlder(oldKey, Duration.ofHours(48));
        makeOlder(freshKey, Duration.ofHours(1));

        job.run();

        assertThat(exists(oldKey)).isFalse();
        assertThat(exists(freshKey)).isTrue();
    }

    @Test
    void deletesAllOldKeysAcrossSeveralBatches() {
        List<String> oldKeys = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String key = createKey();
            makeOlder(key, Duration.ofHours(48));
            oldKeys.add(key);
        }
        var smallBatchJob = new IdempotencyKeyCleanupJob(new IdempotencyProperties(Duration.ofHours(24), 2),
                idempotencyRepository, clock);

        smallBatchJob.run();

        assertThat(oldKeys).noneMatch(this::exists);
    }
}
