package com.klleriston.rinhaBackend2025.service;

import com.klleriston.rinhaBackend2025.client.PaymentProcessorClient;
import com.klleriston.rinhaBackend2025.entity.Payment;
import com.klleriston.rinhaBackend2025.enums.PaymentStatus;
import com.klleriston.rinhaBackend2025.enums.ProcessorType;
import com.klleriston.rinhaBackend2025.repositories.PaymentRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class PaymentProcessorService {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessorService.class);

    private final PaymentRepository repository;
    private final PaymentProcessorClient client;
    private final HealthCheckService healthCheckService;
    private final CircuitBreaker defaultCircuitBreaker;
    private final CircuitBreaker fallbackCircuitBreaker;

    public PaymentProcessorService(
            PaymentRepository repository,
            PaymentProcessorClient client,
            HealthCheckService healthCheckService,
            CircuitBreakerRegistry circuitBreakerRegistry
    ) {
        this.repository = repository;
        this.client = client;
        this.healthCheckService = healthCheckService;
        this.defaultCircuitBreaker = circuitBreakerRegistry.circuitBreaker("default");
        this.fallbackCircuitBreaker = circuitBreakerRegistry.circuitBreaker("fallback");
    }

    @Transactional
    public void processPayment(UUID correlationId) {
        Payment payment = repository.findById(correlationId)
                .orElseThrow(() -> new RuntimeException("Payment not found: " + correlationId));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            log.warn("Payment {} already processed with status {}",
                    correlationId, payment.getStatus());
            return;
        }

        payment.setStatus(PaymentStatus.PROCESSING);
        repository.save(payment);

        ProcessorType selectedProcessor = healthCheckService.selectBestProcessor();

        log.info("Processing payment {} using {}", correlationId, selectedProcessor);

        PaymentProcessorClient.ProcessorResponse response = tryProcessWithCircuitBreaker(
                correlationId,
                payment.getAmount(),
                selectedProcessor
        );

        if (!response.success() && selectedProcessor == ProcessorType.DEFAULT) {
            log.warn("Default processor failed for payment {}, trying fallback", correlationId);
            response = tryProcessWithCircuitBreaker(
                    correlationId,
                    payment.getAmount(),
                    ProcessorType.FALLBACK
            );
        }

        if (response.success()) {
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setProcessorUsed(response.processorUsed().getName());
            payment.setFee(calculateFee(payment.getAmount(), response.processorUsed()));
            log.info("Payment {} completed successfully using {}",
                    correlationId, response.processorUsed());
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            log.error("Payment {} failed after all attempts", correlationId);
        }

        repository.save(payment);
    }

    private PaymentProcessorClient.ProcessorResponse tryProcessWithCircuitBreaker(
            UUID correlationId,
            BigDecimal amount,
            ProcessorType processorType
    ) {
        CircuitBreaker circuitBreaker = processorType == ProcessorType.DEFAULT
                ? defaultCircuitBreaker
                : fallbackCircuitBreaker;

        Supplier<PaymentProcessorClient.ProcessorResponse> supplier = () ->
                client.processPayment(correlationId, amount, processorType);

        try {
            return circuitBreaker.executeSupplier(supplier);
        } catch (Exception e) {
            log.error("Circuit breaker exception for {} processor: {}",
                    processorType, e.getMessage());
            return new PaymentProcessorClient.ProcessorResponse(false, processorType);
        }
    }

    private BigDecimal calculateFee(BigDecimal amount, ProcessorType processorType) {
        double feeRate = processorType.getFee();
        return amount.multiply(BigDecimal.valueOf(feeRate));
    }
}
