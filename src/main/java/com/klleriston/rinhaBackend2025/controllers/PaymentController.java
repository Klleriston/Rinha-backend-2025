package com.klleriston.rinhaBackend2025.controllers;

import com.klleriston.rinhaBackend2025.dtos.PaymentRequest;
import com.klleriston.rinhaBackend2025.dtos.PaymentResponse;
import com.klleriston.rinhaBackend2025.dtos.PaymentSummary;
import com.klleriston.rinhaBackend2025.service.PaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/payments")
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestBody PaymentRequest request
    ) {
        PaymentResponse response = paymentService.createPayment(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/payments/{id}")
    public ResponseEntity<PaymentResponse> getPayment(@PathVariable UUID id) {
        return paymentService.getPayment(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/payments-summary")
    public ResponseEntity<PaymentSummary> getPaymentsSummary(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        PaymentSummary summary = paymentService.getPaymentsSummary(from, to);
        return ResponseEntity.ok(summary);
    }
}
