package dev.kolombetm.payflow.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(@Valid @RequestBody CreatePaymentRequest createPaymentRequest, @RequestHeader("Idempotency-Key") @Size(max = 100) String idempotencyKey, @AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Payment payment = paymentService.createPayment(createPaymentRequest, idempotencyKey, userId);
        return ResponseEntity
                .created(URI.create("/payments/" + payment.getId()))
                .body(PaymentResponse.from(payment));
    }

    @GetMapping("/{id}")
    public PaymentResponse getPayment(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return PaymentResponse.from(this.paymentService.getById(id, userId));
    }

    @PostMapping("/deposits")
    public ResponseEntity<PaymentResponse> deposit(@Valid @RequestBody CreateDepositRequest request, @RequestHeader("Idempotency-Key") @Size(max = 100) String idempotencyKey, @AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        var payment = this.paymentService.createDeposit(request, idempotencyKey, userId);
        return ResponseEntity
                .created(URI.create("/payments/" + payment.getId()))
                .body(PaymentResponse.from(payment));

    }

}
