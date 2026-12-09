package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.payment.CreateDepositRequest;
import dev.kolombetm.payflow.payment.PaymentResponse;
import dev.kolombetm.payflow.payment.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RequestMapping("/admin")
@RestController
public class AdminDepositController {
    private final PaymentService paymentService;

    public AdminDepositController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }


    @PostMapping("/deposits")
    public ResponseEntity<PaymentResponse> deposit(@Valid @RequestBody CreateDepositRequest request, @RequestHeader("Idempotency-Key") @Size(max = 100) String idempotencyKey, @AuthenticationPrincipal Jwt jwt) {
        UUID adminId = UUID.fromString(jwt.getSubject());
        var payment = this.paymentService.createDeposit(request, idempotencyKey, adminId);
        return ResponseEntity
                .created(URI.create("/payments/" + payment.getId()))
                .body(PaymentResponse.from(payment));

    }
}
