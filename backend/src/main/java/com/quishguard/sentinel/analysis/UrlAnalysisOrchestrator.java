package com.quishguard.sentinel.analysis;

import com.quishguard.sentinel.config.PrivacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * URL analysis orchestrator — 2-layer threat analysis as specified in paper.
 *
 * Layer 1 (static + ML): runs synchronously first
 * Layer 2 (GSB + VT + RDAP): run in PARALLEL via CompletableFuture.allOf()
 *
 * Combined score formula:
 *   finalScore = (staticScore * 0.50) + (mlScore * 100 * 0.30) + (externalScore * 0.20)
 *   Cap at 100.
 *
 * Verdict:
 *   0-33  → SAFE
 *   34-65 → SUSPICIOUS
 *   66-100→ DANGEROUS
 */
@Service
public class UrlAnalysisOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(UrlAnalysisOrchestrator.class);

    private final StaticAnalysisService staticAnalysis;
    private final MlScoringService mlScoring;
    private final GoogleSafeBrowsingClient gsbClient;
    private final VirusTotalClient vtClient;
    private final RdapClient rdapClient;
    private final PrivacyConfig privacyConfig;
    private final Executor externalApiExecutor;

    public record AnalysisResult(
        String url,
        int finalScore,
        String verdict,
        double mlScore,
        List<String> staticFlags,
        int staticScore,
        String gsbResult,
        String vtSummary,
        Integer domainAgeDays,
        Boolean sslValid
    ) {}

    public UrlAnalysisOrchestrator(StaticAnalysisService staticAnalysis,
                                   MlScoringService mlScoring,
                                   GoogleSafeBrowsingClient gsbClient,
                                   VirusTotalClient vtClient,
                                   RdapClient rdapClient,
                                   PrivacyConfig privacyConfig,
                                   @Qualifier("externalApiExecutor") Executor externalApiExecutor) {
        this.staticAnalysis = staticAnalysis;
        this.mlScoring = mlScoring;
        this.gsbClient = gsbClient;
        this.vtClient = vtClient;
        this.rdapClient = rdapClient;
        this.privacyConfig = privacyConfig;
        this.externalApiExecutor = externalApiExecutor;
    }

    /**
     * Full 2-layer analysis of a URL.
     */
    public AnalysisResult analyze(String url) {
        // ===== LAYER 1: Static heuristics + ML (synchronous) =====
        List<String> staticFlags = staticAnalysis.analyzeFlags(url);
        int staticScore = staticAnalysis.computeScore(staticFlags);
        boolean sslValid = !staticFlags.contains("SSL_INVALID");

        double mlProbability = mlScoring.predictPhishingProbability(url);
        double mlScore100 = mlProbability * 100;

        // ===== LAYER 2: External APIs in PARALLEL (CompletableFuture.allOf) =====
        String gsbResult = null;
        String vtSummary = null;
        Integer domainAgeDays = null;

        if (!privacyConfig.isOfflineMode()) {
            // Use taskExecutor — NEVER ForkJoinPool.commonPool()
            CompletableFuture<String> gsbFuture =
                CompletableFuture.supplyAsync(() -> gsbClient.check(url), externalApiExecutor);
            CompletableFuture<String> vtFuture =
                CompletableFuture.supplyAsync(() -> vtClient.check(url), externalApiExecutor);
            CompletableFuture<Integer> rdapFuture =
                CompletableFuture.supplyAsync(() -> rdapClient.getDomainAge(url), externalApiExecutor);

            // Wait for all 3 external calls
            CompletableFuture.allOf(gsbFuture, vtFuture, rdapFuture).join();

            gsbResult = gsbFuture.join();
            vtSummary = vtFuture.join();
            domainAgeDays = rdapFuture.join();
        }

        // ===== EXTERNAL API SCORE =====
        int externalScore = computeExternalScore(gsbResult, vtSummary, domainAgeDays);

        // ===== COMBINED SCORE (paper formula) =====
        double finalScoreD = (staticScore * 0.50)
                           + (mlScore100 * 0.30)
                           + (externalScore * 0.20);
        int finalScore = Math.min(100, (int) Math.round(finalScoreD));

        String verdict = computeVerdict(finalScore);

        log.debug("URL: {} | Static: {} | ML: {:.1f}% | External: {} | Final: {} | Verdict: {}",
            url, staticScore, mlProbability * 100, externalScore, finalScore, verdict);

        return new AnalysisResult(
            url, finalScore, verdict, mlProbability,
            staticFlags, staticScore, gsbResult, vtSummary, domainAgeDays, sslValid
        );
    }

    /**
     * Compute external API score:
     *   GSB MALICIOUS       → +40
     *   VT > 5 flagged      → +30
     *   VT 1-5 flagged      → +15
     *   domain age < 30d    → +20
     *   All unavailable     → 0
     */
    private int computeExternalScore(String gsbResult, String vtSummary, Integer domainAgeDays) {
        int score = 0;
        if ("MALICIOUS".equals(gsbResult)) score += 40;
        if (vtSummary != null) {
            int malicious = VirusTotalClient.extractMaliciousCount(vtSummary);
            if (malicious > 5) score += 30;
            else if (malicious >= 1) score += 15;
        }
        if (domainAgeDays != null && domainAgeDays < 30) score += 20;
        return Math.min(score, 100);
    }

    /**
     * Verdict thresholds as specified in paper:
     *   0-33  → SAFE
     *   34-65 → SUSPICIOUS
     *   66-100→ DANGEROUS
     */
    public static String computeVerdict(int score) {
        if (score <= 33) return "SAFE";
        if (score <= 65) return "SUSPICIOUS";
        return "DANGEROUS";
    }
}
