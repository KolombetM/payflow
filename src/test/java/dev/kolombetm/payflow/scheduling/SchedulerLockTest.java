package dev.kolombetm.payflow.scheduling;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class SchedulerLockTest {
    @Autowired
    JdbcTemplate jdbcTemplate;

    private LockProvider lockProvider;

    @BeforeEach
    void setUp() {
        lockProvider = new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(jdbcTemplate)
                        .usingDbTime()
                        .build());
    }

    @Test
    void returnLockWhenLockIsFree() {
        String name = "test-" + UUID.randomUUID();
        LockConfiguration config = new LockConfiguration(
                Instant.now(),
                name,
                Duration.ofMinutes(1),
                Duration.ZERO);

        Optional<SimpleLock> lock = lockProvider.lock(config);

        assertThat(lock).isPresent();
        assertThat(lockProvider.lock(config)).isEmpty();
    }

    @Test
    void lockIsAvailableAgainAfterLockAtMostForExpires() throws InterruptedException {
        String name = "test-" + UUID.randomUUID();
        LockConfiguration config = new LockConfiguration(
                Instant.now(),
                name,
                Duration.ofSeconds(1),
                Duration.ZERO);

        Optional<SimpleLock> lock = lockProvider.lock(config);
        assertThat(lock).isPresent();

        Thread.sleep(1000);
        assertThat(lockProvider.lock(config)).isPresent();
    }

    @Test
    void withLockAtLeastFor1MinuteUnlockDoesNotReleaseTheLockImmediately() {
        String name = "test-" + UUID.randomUUID();
        LockConfiguration config = new LockConfiguration(
                Instant.now(),
                name,
                Duration.ofMinutes(2),
                Duration.ofMinutes(1));

        Optional<SimpleLock> lock = lockProvider.lock(config);
        assertThat(lock).isPresent();

        lock.get().unlock();
        assertThat(lockProvider.lock(config)).isEmpty();
    }

    @Test
    void afterLockTheTableHasARowWithLockName() {
        String name = "test-" + UUID.randomUUID();
        LockConfiguration config = new LockConfiguration(
                Instant.now(),
                name,
                Duration.ofMinutes(1),
                Duration.ZERO);

        Optional<SimpleLock> lock = lockProvider.lock(config);
        assertThat(lock).isPresent();

        String lockedBy = jdbcTemplate.queryForObject(
                "select locked_by from shedlock where name = ?",
                String.class,
                name);
        assertThat(lockedBy).isNotEmpty();
    }

    @Test
    void lockReleasedRightAwayWithUnlockWhenLockAtLeastForIsZero() {
        String name = "test-" + UUID.randomUUID();
        LockConfiguration config = new LockConfiguration(
                Instant.now(),
                name,
                Duration.ofMinutes(1),
                Duration.ZERO);

        Optional<SimpleLock> lock = lockProvider.lock(config);
        assertThat(lock).isPresent();

        lock.get().unlock();
        assertThat(lockProvider.lock(config)).isPresent();
    }
}
