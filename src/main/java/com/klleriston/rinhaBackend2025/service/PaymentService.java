package com.klleriston.rinhaBackend2025.service;

import com.klleriston.rinhaBackend2025.config.RabbitMQConfig;
import com.klleriston.rinhaBackend2025.dtos.PaymentRequest;
import com.klleriston.rinhaBackend2025.dtos.PaymentResponse;
import com.klleriston.rinhaBackend2025.dtos.PaymentSummary;
import com.klleriston.rinhaBackend2025.entity.Payment;
import com.klleriston.rinhaBackend2025.enums.PaymentStatus;
import com.klleriston.rinhaBackend2025.repositories.PaymentRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository repository;
    private final RabbitTemplate rabbitTemplate;

    public PaymentService(PaymentRepository repository, RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public PaymentResponse createPayment(PaymentRequest request) {
        Instant requestedAt = Instant.now();

        Payment payment = new Payment();
        payment.setCorrelationId(request.correlationId());
        payment.setAmount(request.amount());
        payment.setRequestedAt(requestedAt);
        payment.setStatus(PaymentStatus.PENDING);

        repository.save(payment);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.PAYMENT_EXCHANGE,
                RabbitMQConfig.PAYMENT_ROUTING_KEY,
                request.correlationId()
        );

        return new PaymentResponse(
                payment.getCorrelationId(),
                payment.getAmount(),
                payment.getRequestedAt()
        );
    }

    @Transactional(readOnly = true)
    public Optional<PaymentResponse> getPayment(UUID correlationId) {
        return repository.findById(correlationId)
                .map(p -> new PaymentResponse(
                        p.getCorrelationId(),
                        p.getAmount(),
                        p.getRequestedAt()
                ));
    }

    @Transactional(readOnly = true)
    public PaymentSummary getPaymentsSummary(Instant from, Instant to) {
        long totalRequests = repository.countByStatusAndDateRange(
                PaymentStatus.COMPLETED, from, to
        );

        BigDecimal totalAmount = repository.sumAmountByStatusAndDateRange(
                PaymentStatus.COMPLETED, from, to
        );

        BigDecimal totalFee = repository.sumFeeByStatusAndDateRange(
                PaymentStatus.COMPLETED, from, to
        );

        BigDecimal feePerTransaction = totalRequests > 0
                ? totalFee.divide(
                BigDecimal.valueOf(totalRequests),
                2,
                RoundingMode.HALF_UP
        )
                : BigDecimal.ZERO;

        return new PaymentSummary(
                totalRequests,
                totalAmount,
                totalFee,
                feePerTransaction
        );
    }
}
