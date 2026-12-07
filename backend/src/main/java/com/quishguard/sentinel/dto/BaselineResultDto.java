package com.quishguard.sentinel.dto;

/**
 * Baseline comparison result — 3 baselines vs QuishGuard — Java Record.
 * Paper Section VII benchmarking against naive approaches.
 */
public record BaselineResultDto(
        String url,
        // BASELINE_1: No tool — unprotected user
        Integer noToolScore,
        String noToolVerdict,
        // BASELINE_2: GSB only — basic QR scanner app
        Integer gsbOnlyScore,
        String gsbOnlyVerdict,
        Long gsbOnlyLatencyMs,
        // BASELINE_3: Browser-level — fires AFTER phone scanned
        Integer browserLevelScore,
        String browserLevelVerdict,
        Long browserLevelLatencyMs,
        // QuishGuard FULL — intercepts at optical air gap
        Integer quishguardScore,
        String quishguardVerdict,
        Long quishguardLatencyMs
) {}
