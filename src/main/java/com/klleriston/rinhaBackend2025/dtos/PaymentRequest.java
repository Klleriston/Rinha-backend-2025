package com.klleriston.rinhaBackend2025.dtos;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentRequest(
        UUID correlationId,
        BigDecimal amount
) {}