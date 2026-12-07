package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * JPA Entity for individual QR code analysis results within a scan session.
 */
@Entity
@Table(name = "qr_results")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QrResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(name = "session_id", columnDefinition = "uuid", nullable = false)
    private UUID sessionId;

    @Column(name = "page_number")
    private Integer pageNumber;

    @Column(name = "decoded_url", columnDefinition = "TEXT")
    private String decodedUrl;

    @Column(name = "threat_score")
    private Integer threatScore;

    @Column(name = "ml_score")
    private Double mlScore;

    @Column(length = 20)
    private String verdict;

    @Column(name = "domain_age_days")
    private Integer domainAgeDays;

    @Column(name = "ssl_valid")
    private Boolean sslValid;

    @Column(name = "gsb_result", length = 30)
    private String gsbResult;

    @Column(name = "virustotal_summary", length = 100)
    private String virustotalSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "static_flags", columnDefinition = "jsonb")
    private List<String> staticFlags;

    @Column(name = "ablation_config", length = 30)
    private String ablationConfig;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
