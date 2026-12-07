package com.quishguard.sentinel.controller;

import com.quishguard.sentinel.dto.AblationResultDto;
import com.quishguard.sentinel.dto.BaselineResultDto;
import com.quishguard.sentinel.dto.OsrResultDto;
import com.quishguard.sentinel.entity.QrFeedbackEntity;
import com.quishguard.sentinel.repository.QrFeedbackRepository;
import com.quishguard.sentinel.service.AblationService;
import com.quishguard.sentinel.service.BaselineComparisonService;
import com.quishguard.sentinel.service.MetricsService;
import com.quishguard.sentinel.service.OsrExperimentService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Evaluation controller — metrics, ablation, baseline, OSR, feedback.
 */
@RestController
public class EvaluationController {

    private final MetricsService metricsService;
    private final AblationService ablationService;
    private final BaselineComparisonService baselineService;
    private final OsrExperimentService osrService;
    private final QrFeedbackRepository feedbackRepository;

    public EvaluationController(MetricsService metricsService,
                                 AblationService ablationService,
                                 BaselineComparisonService baselineService,
                                 OsrExperimentService osrService,
                                 QrFeedbackRepository feedbackRepository) {
        this.metricsService = metricsService;
        this.ablationService = ablationService;
        this.baselineService = baselineService;
        this.osrService = osrService;
        this.feedbackRepository = feedbackRepository;
    }

    /** GET /api/evaluation/metrics — all 6 performance metrics */
    @GetMapping("/api/evaluation/metrics")
    public ResponseEntity<Map<String, Object>> getMetrics() {
        return ResponseEntity.ok(metricsService.getEvaluationMetrics());
    }

    /** GET /api/evaluation/export — CSV for paper Table 5 */
    @GetMapping(value = "/api/evaluation/export", produces = "text/csv")
    public ResponseEntity<String> exportMetrics() {
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"quishguard-metrics.csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(metricsService.exportCsv());
    }

    /** GET /api/ablation/{url} — 5-config ablation comparison */
    @GetMapping("/api/ablation/{url}")
    public ResponseEntity<AblationResultDto> ablation(
            @PathVariable("url") String url) {
        return ResponseEntity.ok(ablationService.runAblation(
            java.net.URLDecoder.decode(url, java.nio.charset.StandardCharsets.UTF_8)));
    }

    /** GET /api/baseline/{url} — 3-baseline comparison */
    @GetMapping("/api/baseline/{url}")
    public ResponseEntity<BaselineResultDto> baseline(@PathVariable("url") String url) {
        return ResponseEntity.ok(baselineService.compare(
            java.net.URLDecoder.decode(url, java.nio.charset.StandardCharsets.UTF_8)));
    }

    /** POST /api/feedback/{sessionId} — user marks TP/FP */
    @PostMapping("/api/feedback/{sessionId}")
    public ResponseEntity<Map<String, String>> submitFeedback(
            @PathVariable("sessionId") UUID sessionId,
            @RequestBody Map<String, Object> body) {
        QrFeedbackEntity fb = QrFeedbackEntity.builder()
            .sessionId(sessionId)
            .userVerdict((String) body.get("userVerdict"))
            .wasActuallyMalicious((Boolean) body.getOrDefault("wasActuallyMalicious", false))
            .timestamp(LocalDateTime.now())
            .build();
        feedbackRepository.save(fb);
        return ResponseEntity.ok(Map.of("status", "recorded"));
    }

    /** POST /api/osr/log — desktop agent logs OSR experiment */
    @PostMapping("/api/osr/log")
    public ResponseEntity<Map<String, String>> logOsr(@RequestBody Map<String, Object> body) {
        osrService.logExperiment(
            (int) body.getOrDefault("overlayOpacity", 95),
            (String) body.getOrDefault("screenBrightness", "NORMAL"),
            (int) body.getOrDefault("threatScore", 0),
            (String) body.getOrDefault("verdict", "SAFE"),
            (boolean) body.getOrDefault("overlayApplied", false)
        );
        return ResponseEntity.ok(Map.of("status", "logged"));
    }

    /** GET /api/osr/results — OSR matrix results */
    @GetMapping("/api/osr/results")
    public ResponseEntity<Map<String, Object>> getOsrResults() {
        return ResponseEntity.ok(osrService.getOsrMatrix());
    }

    /** GET /api/osr/export — CSV for paper Table 5 */
    @GetMapping(value = "/api/osr/export", produces = "text/csv")
    public ResponseEntity<String> exportOsr() {
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"osr-experiments.csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(osrService.exportCsv());
    }
}
