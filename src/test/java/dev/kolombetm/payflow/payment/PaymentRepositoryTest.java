package dev.kolombetm.payflow.payment;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.account.Account;
import dev.kolombetm.payflow.account.AccountRepository;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.AppUserRepository;
import dev.kolombetm.payflow.user.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;


@DataJpaTest
@Import(TestcontainersConfiguration.class)
public class PaymentRepositoryTest {

    @Autowired
    PaymentRepository paymentRepository;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    TestEntityManager entityManager;
    @Autowired
    AppUserRepository appUserRepository;

    private final Currency CURRENCY = Currency.getInstance("EUR");
    private final Instant YESTERDAY = Instant.parse("2026-11-26T10:00:00Z");
    private final Instant TODAY = Instant.parse("2026-11-27T10:00:00Z");
    private final UUID EXTERNAL_ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private Account bob;
    private Account alis;


    @BeforeEach
    void setup() {
        AppUser owner = appUserRepository.save(
                new AppUser("owner-" + UUID.randomUUID() + "@example.com", "{noop}x", UserRole.USER));
        bob = accountRepository.save(new Account(owner.getId(), "Bob", CURRENCY));
        alis = accountRepository.save(new Account(owner.getId(), "Alis", CURRENCY));
    }

    @Test
    void sumSpentSinceCheckCorrectDate() {
        Payment yesterdayPayment = Payment.create(bob.getId(), alis.getId(), new BigDecimal("150.00"), PaymentType.TRANSFER, YESTERDAY, bob.getOwnerId());
        Payment todayPayment1 = Payment.create(bob.getId(), alis.getId(), new BigDecimal("50.00"), PaymentType.TRANSFER, TODAY, bob.getOwnerId());
        Payment todayPayment2 = Payment.create(bob.getId(), alis.getId(), new BigDecimal("250.00"), PaymentType.TRANSFER, TODAY, bob.getOwnerId());
        Payment todayPayment3 = Payment.create(alis.getId(), bob.getId(), new BigDecimal("250.00"), PaymentType.TRANSFER, TODAY, alis.getOwnerId());
        Payment deposit = Payment.create(EXTERNAL_ACCOUNT_ID, bob.getId(), new BigDecimal("1000.00"), PaymentType.DEPOSIT, TODAY, bob.getOwnerId());
        Payment transferDeposit = Payment.create(bob.getId(), alis.getId(),  new BigDecimal("100.00"), PaymentType.DEPOSIT, TODAY, bob.getOwnerId());

        paymentRepository.save(yesterdayPayment);
        paymentRepository.save(todayPayment1);
        paymentRepository.save(todayPayment2);
        paymentRepository.save(todayPayment3);
        paymentRepository.save(deposit);
        paymentRepository.save(transferDeposit);
        entityManager.flush();

        assertThat(paymentRepository.sumSpentSince(bob.getId(), PaymentType.TRANSFER, PaymentStatus.COMPLETED, TODAY)).isEqualByComparingTo(new BigDecimal("300.00"));
        assertThat(paymentRepository.sumSpentSince(alis.getId(), PaymentType.TRANSFER, PaymentStatus.COMPLETED, TODAY)).isEqualByComparingTo(new BigDecimal("250.00"));
        assertThat(paymentRepository.sumSpentSince(bob.getId(), PaymentType.TRANSFER, PaymentStatus.COMPLETED, YESTERDAY)).isEqualByComparingTo(new BigDecimal("450.00"));
        assertThat(paymentRepository.sumSpentSince(EXTERNAL_ACCOUNT_ID, PaymentType.DEPOSIT, PaymentStatus.COMPLETED, TODAY)).isEqualByComparingTo(new BigDecimal("1000.00"));
    }

    @Test
    void paymentPageReturnedCorrectly() {
        Payment payment1 = Payment.create(bob.getId(), alis.getId(), new BigDecimal("150.00"), PaymentType.TRANSFER, Instant.parse("2026-11-25T10:00:00Z"), bob.getOwnerId());
        Payment payment2 = Payment.create(bob.getId(), alis.getId(), new BigDecimal("151.00"), PaymentType.TRANSFER, YESTERDAY, bob.getOwnerId());
        Payment payment3 = Payment.create(bob.getId(), alis.getId(), new BigDecimal("152.00"), PaymentType.TRANSFER, Instant.parse("2026-11-27T11:00:00Z"), bob.getOwnerId());
        Payment payment4 = Payment.create(alis.getId(), bob.getId(), new BigDecimal("153.00"), PaymentType.TRANSFER, Instant.parse("2026-11-25T10:00:00Z"), alis.getOwnerId());
        Payment payment5 = Payment.create(alis.getId(), bob.getId(), new BigDecimal("154.00"), PaymentType.TRANSFER, YESTERDAY, alis.getOwnerId());
        Payment payment6 = Payment.create(alis.getId(), bob.getId(), new BigDecimal("155.00"), PaymentType.TRANSFER, Instant.parse("2026-11-27T12:00:00Z"), alis.getOwnerId());
        Payment depositBob = Payment.create(EXTERNAL_ACCOUNT_ID, bob.getId(), new BigDecimal("1005.00"), PaymentType.DEPOSIT, TODAY, alis.getOwnerId());
        Payment depositAlis = Payment.create(EXTERNAL_ACCOUNT_ID, alis.getId(), new BigDecimal("10.00"), PaymentType.DEPOSIT, TODAY, alis.getOwnerId());

        paymentRepository.save(payment1);
        paymentRepository.save(payment2);
        paymentRepository.save(payment3);
        paymentRepository.save(payment4);
        paymentRepository.save(payment5);
        paymentRepository.save(payment6);
        paymentRepository.save(depositBob);
        paymentRepository.save(depositAlis);
        entityManager.flush();

        Pageable pageable = PageRequest.of(0, 2,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Payment> page = paymentRepository.getAllPaymentsByAccountId(bob.getId(), pageable);

        assertThat(page.getTotalElements()).isEqualTo(7);
        assertThat(page.getTotalPages()).isEqualTo(4);
        assertThat(page.getContent())
                .extracting(Payment::getId)
                .containsExactly(payment6.getId(), payment3.getId());
    }
}
