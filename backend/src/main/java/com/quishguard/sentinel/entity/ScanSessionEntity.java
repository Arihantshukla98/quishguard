package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA Entity for scan sessions — tracks each file/URL scan event.
 */
@Entity
@Table(name = "scan_sessions",
       indexes = @Index(name = "idx_scan_sessions_user_id",
                        columnList = "user_id, created_at DESC"))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanSessionEntity {

    @Id
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(name = "user_id", columnDefinition = "uuid")
    private UUID userId;

    @Column(name = "filename_original", length = 500)
    private String filenameOriginal;

    @Column(name = "file_type", length = 20)
    private String fileType;

    @Column(name = "pages_scanned")
    private Integer pagesScanned;

    @Column(name = "qr_count")
    private Integer qrCount;

    @Column(name = "overall_verdict", length = 20)
    private String overallVerdict;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "scan_duration_ms")
    private Long scanDurationMs;

    @Column(length = 20)
    @Builder.Default
    private String source = "WEB";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
