package com.quishguard.sentinel.controller;

import com.quishguard.sentinel.dto.DatasetStatsDto;
import com.quishguard.sentinel.service.DatasetBuilderService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Dataset controller — QuishDB operations (ADMIN only for build).
 */
@RestController
@RequestMapping("/api/dataset")
public class DatasetController {

    private final DatasetBuilderService datasetBuilderService;

    public DatasetController(DatasetBuilderService datasetBuilderService) {
        this.datasetBuilderService = datasetBuilderService;
    }

    /** POST /api/dataset/build — triggers async QuishDB build (ADMIN only) */
    @PostMapping("/build")
    public ResponseEntity<Map<String, String>> build() {
        datasetBuilderService.buildDatasetAsync();
        return ResponseEntity.accepted().body(
            Map.of("status", "BUILDING", "message",
                   "QuishDB build started asynchronously. Check /api/dataset/stats for progress."));
    }

    /** GET /api/dataset/stats — count stats */
    @GetMapping("/stats")
    public ResponseEntity<DatasetStatsDto> stats() {
        return ResponseEntity.ok(datasetBuilderService.getStats());
    }

    /** GET /api/dataset/export — labels.csv download */
    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<String> export() {
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"quishdb-labels.csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(datasetBuilderService.exportLabelsCsv());
    }
}
