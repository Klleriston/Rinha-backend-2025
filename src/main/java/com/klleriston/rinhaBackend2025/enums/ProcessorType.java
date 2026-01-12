package com.klleriston.rinhaBackend2025.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ProcessorType {
    DEFAULT("default", 0.01),
    FALLBACK("fallback", 0.02);

    private final String name;
    private final double fee;
}