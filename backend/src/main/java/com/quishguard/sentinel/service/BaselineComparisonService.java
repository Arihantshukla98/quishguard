package com.quishguard.sentinel.service;

import com.quishguard.sentinel.dto.BaselineResultDto;
import com.quishguard.sentinel.analysis.GoogleSafeBrowsingClient;
import com.quishguard.sentinel.analysis.StaticAnalysisService;
import com.quishguard.sentinel.analysis.UrlAnalysisOrchestrator;
import org.springframework.stereotype.Service;

/**
 * Baseline comparison service — 3 baselines vs QuishGuard (paper Section VII).
 * BASELINE_1: No tool — score=0, verdict=SAFE (unprotected user)
 * BASELINE_2: GSB only — basic QR scanner app
 * BASELINE_3: Browser-level — GSB + 3s artificial delay (fires AFTER phone scanned)
 */
@Service
public class BaselineComparisonService {

    private final GoogleSafeBrowsingClient gsbClient;
    private final UrlAnalysisOrchestrator orchestrator;

    public BaselineComparisonService(GoogleSafeBrowsingClient gsbClient,
                                     UrlAnalysisOrchestrator orchestrator) {
        this.gsbClient = gsbClient;
        this.orchestrator = orchestrator;
    }

    public BaselineResultDto compare(String url) {
        // BASELINE_1: No tool
        int noToolScore = 0;
        String noToolVerdict = "SAFE";

        // BASELINE_2: GSB only
        long gsbStart = System.currentTimeMillis();
        String gsbResult = null;
        try { gsbResult = gsbClient.check(url); } catch (Exception ignored) {}
        long gsbLatency = System.currentTimeMillis() - gsbStart;
        int gsbScore = "MALICIOUS".equals(gsbResult) ? 100 : 0;
        String gsbVerdict = "MALICIOUS".equals(gsbResult) ? "DANGEROUS" : "SAFE";

        // BASELINE_3: Browser-level (GSB + 3 second artificial delay)
        long browserStart = System.currentTimeMillis();
        try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
        long browserLatency = System.currentTimeMillis() - browserStart + gsbLatency;
        // Same result as GSB but arrives too late — phone has already scanned
        int browserScore = gsbScore;
        String browserVerdict = gsbVerdict;

        // QuishGuard FULL
        long qgStart = System.currentTimeMillis();
        UrlAnalysisOrchestrator.AnalysisResult qgResult = orchestrator.analyze(url);
        long qgLatency = System.currentTimeMillis() - qgStart;

        return new BaselineResultDto(
            url,
            noToolScore, noToolVerdict,
            gsbScore, gsbVerdict, gsbLatency,
            browserScore, browserVerdict, browserLatency,
            qgResult.finalScore(), qgResult.verdict(), qgLatency
        );
    }
}
