package dev.kolombetm.payflow.ledger;

import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.account.CreateAccountRequest;
import dev.kolombetm.payflow.account.InsufficientFundsException;
import dev.kolombetm.payflow.payment.CreateDepositRequest;
import dev.kolombetm.payflow.payment.CreatePaymentRequest;
import dev.kolombetm.payflow.payment.PaymentService;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import dev.kolombetm.payflow.TestcontainersConfiguration;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class ReconciliationServiceTest {
    @Autowired
    private AccountService accountService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private ReconciliationService reconciliationService;
    @Autowired
    private UserService userService;

    private Account fromAccount;
    private Account toAccount;
    private AppUser user;
    private AppUser admin;

    @BeforeEach
    void setUp() {
        user = userService.createUser("user@test" + UUID.randomUUID() + ".com", "password123", UserRole.USER);
        admin = userService.createUser("user@test" + UUID.randomUUID() + ".com", "password123", UserRole.ADMIN);
        fromAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Max", Currency.getInstance("EUR")));
        toAccount = accountService.createAccount(user.getId(), new CreateAccountRequest("Rick", Currency.getInstance("EUR")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deposit() {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), admin.getId());
        ReconciliationReport report = reconciliationService.check();
        assertThat(report.isConsistent()).isTrue();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void transfer() {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), admin.getId());
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        assertThat(reconciliationService.check().isConsistent()).isTrue();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void declinedTransfer() {
        paymentService.createDeposit(new CreateDepositRequest(fromAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), admin.getId());
        paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        try {
            paymentService.createPayment(new CreatePaymentRequest(fromAccount.getId(), toAccount.getId(), new BigDecimal("1000")), UUID.randomUUID().toString(), user.getId());
        } catch (InsufficientFundsException _) {}
        assertThat(reconciliationService.check().isConsistent()).isTrue();
    }

    @Test
    void callWithNoUserThrowsAuthenticationCredentialsNotFoundException() {
        assertThatThrownBy(() ->
                reconciliationService.check()
        ).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    @WithMockUser(roles = "USER")
    void callWithNoAdminUserThrowsAuthorizationDeniedException() {
        assertThatThrownBy(() ->
                reconciliationService.check()
        ).isInstanceOf(AuthorizationDeniedException.class);
    }
}
