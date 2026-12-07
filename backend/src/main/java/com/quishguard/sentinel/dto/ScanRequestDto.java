package com.quishguard.sentinel.dto;

/**
 * Scan request for URL-only analysis from desktop agent — Java Record.
 */
public record ScanRequestDto(
        String url,
        Boolean qrOnScreen,
        Double cursorVelocity,
        Double dwellTimeMs
) {}
