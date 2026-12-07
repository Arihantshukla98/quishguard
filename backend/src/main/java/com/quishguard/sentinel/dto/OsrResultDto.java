package com.quishguard.sentinel.dto;

/**
 * OSR experiment result — Java Record.
 * Novel Contribution 2: Optical Suppression Rate metric.
 */
public record OsrResultDto(
        Integer overlayOpacity,
        String screenBrightness,
        Integer threatScore,
        String verdict,
        Boolean overlayApplied,
        String timestamp
) {}
