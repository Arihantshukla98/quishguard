package com.quishguard.sentinel.dto;

/**
 * QuishDB dataset statistics — Java Record.
 */
public record DatasetStatsDto(
        Long maliciousCount,
        Long benignCount,
        Long totalCount,
        Long buildTimeMs,
        String status
) {}
