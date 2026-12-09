package dev.kolombetm.payflow.payment;

import dev.kolombetm.payflow.account.Account;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import dev.kolombetm.payflow.TestcontainersConfiguration;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class ConcurrentTransferTest {

    @Autowired
    private AccountService accountService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private UserService userService;

    private Account fromAccount;
    private Account toAccount;
    private AppUser user;
    private AppUser admin;

    @BeforeEach
    public void setup() {
        admin = userService.createUser("example@test" + UUID.randomUUID() + ".com", "password123", UserRole.ADMIN);
        user = userService.createUser("example@test" + UUID.randomUUID() + ".com", "password123", UserRole.USER);
        fromAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Bob", Currency.getInstance("EUR")));
        toAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("John", Currency.getInstance("EUR")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void twoConcurrentTransfersCannotOverdraw() throws Exception {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100")), UUID.randomUUID().toString(), admin.getId());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<String> first = pool.submit(transfer(start, fromAccount.getId(), toAccount.getId(), new BigDecimal("60")));
        Future<String> second = pool.submit(transfer(start, fromAccount.getId(), toAccount.getId(), new BigDecimal("60")));
        start.countDown();

        System.out.println(first.get() + " / " + second.get());
        pool.shutdown();

        assertThat(accountService.getById(fromAccount.getId()).getBalance()).isEqualByComparingTo(new BigDecimal("40"));
        assertThat(accountService.getById(toAccount.getId()).getBalance()).isEqualByComparingTo(new BigDecimal("60"));

        List<String> results = List.of(first.get(), second.get());
        System.out.println(results);

        assertThat(results).containsOnlyOnce("OK");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void twoConcurrentTransfersDeadLock() throws Exception {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("100")), UUID.randomUUID().toString(), admin.getId());
        paymentService.createDeposit(new CreateDepositRequest(toAccount.getId(), new BigDecimal("100")), UUID.randomUUID().toString(), admin.getId());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<String> first = pool.submit(transfer(start, fromAccount.getId(), toAccount.getId(), new BigDecimal("10")));
        Future<String> second = pool.submit(transfer(start, toAccount.getId(), fromAccount.getId(), new BigDecimal("10")));
        start.countDown();

        System.out.println(first.get() + " / " + second.get());
        pool.shutdown();

        assertThat(accountService.getById(fromAccount.getId()).getBalance()).isEqualByComparingTo(new BigDecimal("100"));
        assertThat(accountService.getById(toAccount.getId()).getBalance()).isEqualByComparingTo(new BigDecimal("100"));

        List<String> results = List.of(first.get(), second.get());
        System.out.println(results);

        assertThat(results).containsOnly("OK");
    }

    private Callable<String> transfer(CountDownLatch start, UUID from, UUID to, BigDecimal amount) {
        return () -> {
            start.await();
            try {
                paymentService.createPayment(new CreatePaymentRequest(from, to, amount), UUID.randomUUID().toString(), user.getId());
                return "OK";
            } catch (Exception e) {
                return e.getClass().getSimpleName() + ": " + e.getMessage();
            }
        };
    }
}
