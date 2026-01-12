package com.klleriston.rinhaBackend2025.dtos;

import java.math.BigDecimal;

public record PaymentSummary(
        long totalRequests,
        BigDecimal totalAmount,
        BigDecimal totalFee,
        BigDecimal feePerTransaction
) {}
