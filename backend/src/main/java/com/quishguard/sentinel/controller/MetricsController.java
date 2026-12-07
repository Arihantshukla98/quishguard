package com.quishguard.sentinel.controller;

import com.quishguard.sentinel.dto.MetricsDto;
import com.quishguard.sentinel.service.MetricsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Metrics controller — desktop agent CPU/RAM reporting.
 */
@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> submit(@RequestBody MetricsDto dto) {
        metricsService.recordMetrics(dto);
        return ResponseEntity.ok(Map.of("status", "recorded"));
    }
}
