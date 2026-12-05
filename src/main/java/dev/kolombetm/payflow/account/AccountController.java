package dev.kolombetm.payflow.account;

import dev.kolombetm.payflow.common.PageResponse;
import dev.kolombetm.payflow.payment.Payment;
import dev.kolombetm.payflow.payment.PaymentResponse;
import dev.kolombetm.payflow.payment.PaymentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/accounts")
public class AccountController {
    private final AccountService accountService;
    private final PaymentService paymentService;

    public AccountController(AccountService accountService, PaymentService paymentService) {
        this.accountService = accountService;
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request, @AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Account account = accountService.createAccount(userId, request);
        return ResponseEntity
                .created(URI.create("/accounts/" + account.getId()))
                .body(AccountResponse.from(account));
    }

    @GetMapping("/{accountId}")
    public AccountResponse get(@PathVariable UUID accountId, @AuthenticationPrincipal Jwt jwt) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        return AccountResponse.from(accountService.getOwnedAccount(ownerId, accountId));
    }

    @GetMapping("/{accountId}/payments")
    public PageResponse<PaymentResponse> getPayments(@PathVariable UUID accountId, @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable, @AuthenticationPrincipal Jwt jwt) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        // Check if user owns account. Throws 404 if not
        accountService.getOwnedAccount(ownerId, accountId);
        Page<Payment> payments = paymentService.findByAccountId(accountId, pageable);
        return PageResponse.from(payments.map(PaymentResponse::from));
    }

    @GetMapping
    public PageResponse<AccountResponse> getAccounts( @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable, @AuthenticationPrincipal Jwt jwt) {
        UUID realOwner =  UUID.fromString(jwt.getSubject());
        Page<Account> accounts = accountService.findOwnedAccounts(realOwner, pageable);
        return PageResponse.from(accounts.map(AccountResponse::from));
    }
}
