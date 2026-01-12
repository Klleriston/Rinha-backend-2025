package com.klleriston.rinhaBackend2025.repositories;

import com.klleriston.rinhaBackend2025.entity.Payment;
import com.klleriston.rinhaBackend2025.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    @Query("""
        SELECT COUNT(p) 
        FROM Payment p 
        WHERE p.status = :status
        AND (:from IS NULL OR p.requestedAt >= :from)
        AND (:to IS NULL OR p.requestedAt <= :to)
    """)
    long countByStatusAndDateRange(
            @Param("status") PaymentStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
        SELECT COALESCE(SUM(p.amount), 0) 
        FROM Payment p 
        WHERE p.status = :status
        AND (:from IS NULL OR p.requestedAt >= :from)
        AND (:to IS NULL OR p.requestedAt <= :to)
    """)
    BigDecimal sumAmountByStatusAndDateRange(
            @Param("status") PaymentStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
        SELECT COALESCE(SUM(p.fee), 0) 
        FROM Payment p 
        WHERE p.status = :status
        AND (:from IS NULL OR p.requestedAt >= :from)
        AND (:to IS NULL OR p.requestedAt <= :to)
    """)
    BigDecimal sumFeeByStatusAndDateRange(
            @Param("status") PaymentStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to
    );
}