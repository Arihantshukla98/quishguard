package com.quishguard.sentinel.service;

import com.quishguard.sentinel.dto.AblationResultDto;
import com.quishguard.sentinel.analysis.StaticAnalysisService;
import com.quishguard.sentinel.analysis.MlScoringService;
import com.quishguard.sentinel.analysis.GoogleSafeBrowsingClient;
import com.quishguard.sentinel.analysis.VirusTotalClient;
import com.quishguard.sentinel.analysis.RdapClient;
import com.quishguard.sentinel.analysis.UrlAnalysisOrchestrator;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Ablation study service — 5 configurations for paper Section VI.
 * CONFIG_A: heuristics only
 * CONFIG_B: ML only
 * CONFIG_C: external APIs only
 * CONFIG_D: local only (heuristics + ML, no external)
 * CONFIG_E: full system
 */
@Service
public class AblationService {

    private final StaticAnalysisService staticAnalysis;
    private final MlScoringService mlScoring;
    private final GoogleSafeBrowsingClient gsbClient;
    private final VirusTotalClient vtClient;
    private final RdapClient rdapClient;

    public AblationService(StaticAnalysisService staticAnalysis,
                           MlScoringService mlScoring,
                           GoogleSafeBrowsingClient gsbClient,
                           VirusTotalClient vtClient,
                           RdapClient rdapClient) {
        this.staticAnalysis = staticAnalysis;
        this.mlScoring = mlScoring;
        this.gsbClient = gsbClient;
        this.vtClient = vtClient;
        this.rdapClient = rdapClient;
    }

    public AblationResultDto runAblation(String url) {
        // CONFIG_A: heuristics only
        List<String> flags = staticAnalysis.analyzeFlags(url);
        int heuristicsScore = staticAnalysis.computeScore(flags);
        String heuristicsVerdict = UrlAnalysisOrchestrator.computeVerdict(heuristicsScore);

        // CONFIG_B: ML only
        double mlProb = mlScoring.predictPhishingProbability(url);
        int mlScore = (int) Math.round(mlProb * 100);
        String mlVerdict = UrlAnalysisOrchestrator.computeVerdict(mlScore);

        // CONFIG_C: external APIs only
        String gsbResult = null;
        String vtResult = null;
        Integer domainAge = null;
        try {
            gsbResult = gsbClient.check(url);
            vtResult = vtClient.check(url);
            domainAge = rdapClient.getDomainAge(url);
        } catch (Exception ignored) {}

        int externalScore = computeExternalScore(gsbResult, vtResult, domainAge);
        String externalVerdict = UrlAnalysisOrchestrator.computeVerdict(externalScore);

        // CONFIG_D: local only (heuristics + ML, no external)
        int localScore = (int) Math.round((heuristicsScore * 0.6) + (mlScore * 0.4));
        localScore = Math.min(100, localScore);
        String localVerdict = UrlAnalysisOrchestrator.computeVerdict(localScore);

        // CONFIG_E: full system
        int fullScore = (int) Math.round(
            (heuristicsScore * 0.50) + (mlScore * 0.30) + (externalScore * 0.20));
        fullScore = Math.min(100, fullScore);
        String fullVerdict = UrlAnalysisOrchestrator.computeVerdict(fullScore);

        return new AblationResultDto(
            url,
            heuristicsScore, heuristicsVerdict,
            mlScore, mlVerdict,
            externalScore, externalVerdict,
            localScore, localVerdict,
            fullScore, fullVerdict
        );
    }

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
}
