package com.quishguard.sentinel.dto;

import java.util.List;

/**
 * Individual QR code analysis result — Java Record.
 */
public record QrResultDto(
        String id,
        String sessionId,
        Integer pageNumber,
        String decodedUrl,
        Integer threatScore,
        Double mlScore,
        String verdict,
        Integer domainAgeDays,
        Boolean sslValid,
        String gsbResult,
        String virustotalSummary,
        List<String> staticFlags,
        String ablationConfig,
        String createdAt
) {}
