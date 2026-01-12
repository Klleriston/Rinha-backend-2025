package com.klleriston.rinhaBackend2025.dtos;

import java.time.Instant;

public record HealthStatus(
        boolean healthy,
        int delay,
        Instant lastCheck
) {}
