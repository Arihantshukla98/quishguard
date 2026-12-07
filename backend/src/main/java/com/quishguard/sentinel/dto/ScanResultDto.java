package com.quishguard.sentinel.dto;

import java.util.List;

/**
 * Full scan result returned after upload — Java Record.
 */
public record ScanResultDto(
        String sessionId,
        String filenameOriginal,
        String fileType,
        Integer pagesScanned,
        Integer qrCount,
        String overallVerdict,
        Long latencyMs,
        List<QrResultDto> qrResults,
        String createdAt
) {}
