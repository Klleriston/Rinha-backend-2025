package com.klleriston.rinhaBackend2025.dtos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID correlationId,
        BigDecimal amount,
        Instant requestedAt
) {}
