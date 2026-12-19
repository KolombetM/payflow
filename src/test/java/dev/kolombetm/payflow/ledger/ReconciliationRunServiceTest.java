package dev.kolombetm.payflow.ledger;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;

import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class ReconciliationRunServiceTest {
    @Autowired
    ReconciliationRunService runService;
    @Autowired
    ReconciliationRunRepository runRepository;
    @Autowired
    UserService userService;
    @Autowired
    AccountService accountService;
    @Autowired
    JdbcTemplate jdbcTemplate;

    private AppUser admin;

    @BeforeEach
    void setUp() {
        admin = userService.createUser("admin-" + UUID.randomUUID() + "@example.com", "password123", UserRole.ADMIN);
    }

    private ReconciliationRun reload(ReconciliationRun run) {
        return runRepository.findById(run.getId()).orElseThrow();
    }

    @Test
    void scheduledRunWorksWithoutSecurityContext() {
        ReconciliationRun run = runService.runScheduled();

        ReconciliationRun saved = reload(run);
        assertThat(saved.getTrigger()).isEqualTo(ReconciliationTrigger.SCHEDULED);
        assertThat(saved.getTriggeredBy()).isNull();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void manualRunIsSavedWithAdminAsInitiator() {
        ReconciliationRun run = runService.runManual(admin.getId());

        ReconciliationRun saved = reload(run);
        assertThat(saved.getTrigger()).isEqualTo(ReconciliationTrigger.MANUAL);
        assertThat(saved.getTriggeredBy()).isEqualTo(admin.getId());
        assertThat(saved.getStartedAt()).isBeforeOrEqualTo(saved.getFinishedAt());
    }

    @Test
    void manualRunWithoutUserIsRejected() {
        assertThatThrownBy(() -> runService.runManual(admin.getId()))
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    @WithMockUser(roles = "USER")
    void manualRunByUserIsDenied() {
        assertThatThrownBy(() -> runService.runManual(admin.getId()))
                .isInstanceOf(AuthorizationDeniedException.class);
    }

    @Test
    void balanceMismatchIsRecordedAsDiscrepancy() {
        AppUser owner = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);
        UUID accountId = accountService.createAccount(owner.getId(),
                new CreateAccountRequest("Owner", Currency.getInstance("EUR"))).getId();

        jdbcTemplate.update("update accounts set balance = balance + 1 where id = ?", accountId);
        try {
            ReconciliationRun saved = reload(runService.runScheduled());

            assertThat(saved.isConsistent()).isFalse();
            assertThat(saved.getDiscrepancies())
                    .contains(new Discrepancy(DiscrepancyType.BALANCE_MISMATCH, accountId.toString()));
        } finally {
            jdbcTemplate.update("update accounts set balance = balance - 1 where id = ?", accountId);
        }
    }
}
}
