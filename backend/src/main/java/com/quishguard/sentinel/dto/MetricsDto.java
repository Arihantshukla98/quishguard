package com.quishguard.sentinel.dto;

/**
 * System metrics submission from desktop agent — Java Record.
 */
public record MetricsDto(
        String timestamp,
        Double cpuPercent,
        Double ramMb,
        Boolean qrOnScreen,
        String source
) {}
