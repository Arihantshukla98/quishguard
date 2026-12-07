package com.quishguard.sentinel.dto;

/**
 * Scan history item — Java Record.
 */
public record ScanHistoryDto(
        String sessionId,
        String filenameOriginal,
        String fileType,
        Integer qrCount,
        String overallVerdict,
        Long latencyMs,
        String createdAt
) {}
