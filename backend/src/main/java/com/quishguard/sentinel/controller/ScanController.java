package com.quishguard.sentinel.controller;

import com.quishguard.sentinel.analysis.UrlAnalysisOrchestrator;
import com.quishguard.sentinel.dto.QrResultDto;
import com.quishguard.sentinel.dto.ScanRequestDto;
import com.quishguard.sentinel.dto.ScanResultDto;
import com.quishguard.sentinel.dto.ScanHistoryDto;
import com.quishguard.sentinel.entity.QrResultEntity;
import com.quishguard.sentinel.entity.ScanSessionEntity;
import com.quishguard.sentinel.exception.RateLimitExceededException;
import com.quishguard.sentinel.exception.ScanNotFoundException;
import com.quishguard.sentinel.repository.QrResultRepository;
import com.quishguard.sentinel.repository.ScanSessionRepository;
import com.quishguard.sentinel.service.AuditLogService;
import com.quishguard.sentinel.service.OsrExperimentService;
import com.quishguard.sentinel.service.ReportService;
import com.quishguard.sentinel.service.ScanHistoryService;
import com.quishguard.sentinel.service.ScanService;
import com.quishguard.sentinel.config.RateLimitConfig;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Scan controller — file upload, history, result retrieval, PDF download.
 * Also handles desktop agent direct URL analysis.
 */
@RestController
@RequestMapping("/api/scan")
public class ScanController {

    private final ScanService scanService;
    private final ScanHistoryService historyService;
    private final ReportService reportService;
    private final UrlAnalysisOrchestrator orchestrator;
    private final ScanSessionRepository sessionRepository;
    private final QrResultRepository qrResultRepository;
    private final OsrExperimentService osrService;
    private final AuditLogService auditLogService;
    private final ConcurrentHashMap<String, Bucket> scanBuckets;

    public ScanController(ScanService scanService,
                          ScanHistoryService historyService,
                          ReportService reportService,
                          UrlAnalysisOrchestrator orchestrator,
                          ScanSessionRepository sessionRepository,
                          QrResultRepository qrResultRepository,
                          OsrExperimentService osrService,
                          AuditLogService auditLogService,
                          @Qualifier("scanBuckets") ConcurrentHashMap<String, Bucket> scanBuckets) {
        this.scanService = scanService;
        this.historyService = historyService;
        this.reportService = reportService;
        this.orchestrator = orchestrator;
        this.sessionRepository = sessionRepository;
        this.qrResultRepository = qrResultRepository;
        this.osrService = osrService;
        this.auditLogService = auditLogService;
        this.scanBuckets = scanBuckets;
    }

    /**
     * POST /api/scan/upload — web file upload (image or PDF).
     * Anonymous: images only. Authenticated: images + PDF.
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ScanResultDto> upload(
            @RequestParam("file") MultipartFile file,
            Authentication auth,
            HttpServletRequest request) throws Exception {

        boolean isAuth = auth != null && auth.isAuthenticated();
        String userId = isAuth ? auth.getName() : null;

        // Rate limiting
        String bucketKey = isAuth ? "user:" + userId : "ip:" + getClientIp(request);
        Bucket bucket = scanBuckets.computeIfAbsent(bucketKey,
            k -> isAuth ? RateLimitConfig.createAuthenticatedBucket()
                        : RateLimitConfig.createAnonymousBucket());

        if (!bucket.tryConsume(1)) {
            throw new RateLimitExceededException("Rate limit exceeded");
        }

        ScanResultDto result = scanService.processScan(
            file, file.getOriginalFilename(), isAuth, userId);
        return ResponseEntity.ok(result);
    }

    /**
     * POST /api/scan/desktop — desktop agent direct URL analysis.
     */
    @PostMapping("/desktop")
    public ResponseEntity<Map<String, Object>> desktopAnalyze(
            @RequestBody ScanRequestDto request) {

        UrlAnalysisOrchestrator.AnalysisResult result = orchestrator.analyze(request.url());

        // Log OSR experiment
        int opacity = result.finalScore() >= 90 ? 100
                    : result.finalScore() >= 70 ? 95
                    : result.finalScore() >= 50 ? 75 : 50;
        osrService.logExperiment(opacity, "NORMAL", result.finalScore(),
                result.verdict(), !result.verdict().equals("SAFE"));

        return ResponseEntity.ok(Map.of(
            "url", result.url(),
            "threatScore", result.finalScore(),
            "verdict", result.verdict(),
            "mlScore", result.mlScore(),
            "staticFlags", result.staticFlags(),
            "gsbResult", result.gsbResult() != null ? result.gsbResult() : "GSB_UNAVAILABLE",
            "vtSummary", result.vtSummary() != null ? result.vtSummary() : "VT_UNAVAILABLE"
        ));
    }

    /**
     * GET /api/scan/history — last 5 sessions for authenticated user.
     */
    @GetMapping("/history")
    public ResponseEntity<List<ScanHistoryDto>> history(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return ResponseEntity.ok(historyService.getAnonymousHistory());
        }
        return ResponseEntity.ok(historyService.getHistory(auth.getName()));
    }

    /**
     * GET /api/scan/{sessionId} — get full scan result.
     */
    @GetMapping("/{sessionId}")
    public ResponseEntity<ScanResultDto> getSession(@PathVariable("sessionId") UUID sessionId,
                                                     Authentication auth) {
        ScanSessionEntity session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new ScanNotFoundException("Session not found: " + sessionId));

        List<QrResultEntity> qrResults = qrResultRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);

        List<QrResultDto> qrDtos = qrResults.stream()
            .map(e -> new QrResultDto(
                e.getId().toString(), e.getSessionId().toString(), e.getPageNumber(),
                e.getDecodedUrl(), e.getThreatScore(), e.getMlScore(), e.getVerdict(),
                e.getDomainAgeDays(), e.getSslValid(), e.getGsbResult(),
                e.getVirustotalSummary(), e.getStaticFlags(), e.getAblationConfig(),
                e.getCreatedAt() != null ? e.getCreatedAt().toString() : null
            ))
            .collect(Collectors.toList());

        ScanResultDto dto = new ScanResultDto(
            session.getId().toString(), session.getFilenameOriginal(),
            session.getFileType(), session.getPagesScanned(), session.getQrCount(),
            session.getOverallVerdict(), session.getLatencyMs(),
            qrDtos, session.getCreatedAt() != null ? session.getCreatedAt().toString() : null
        );

        return ResponseEntity.ok(dto);
    }

    /**
     * GET /api/scan/{sessionId}/report — download PDF report.
     */
    @GetMapping("/{sessionId}/report")
    public ResponseEntity<byte[]> downloadReport(@PathVariable("sessionId") UUID sessionId,
                                                  Authentication auth) {
        byte[] pdf = reportService.generateReport(sessionId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"QuishGuard-Report-" + sessionId + ".pdf\"")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf);
    }

    /**
     * POST /api/feedback/{sessionId} — user marks TP/FP.
     */
    @PostMapping("/feedback/{sessionId}")
    public ResponseEntity<Map<String, String>> submitFeedback(
            @PathVariable("sessionId") UUID sessionId,
            @RequestBody Map<String, Object> body,
            Authentication auth) {
        auditLogService.log("USER_FEEDBACK",
            "session=" + sessionId + " verdict=" + body.get("userVerdict"));
        return ResponseEntity.ok(Map.of("status", "recorded"));
    }

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
    }
}
