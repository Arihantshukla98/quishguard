package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * JPA Entity for URL analysis cache — SHA-256 keyed, with TTL expiry.
 */
@Entity
@Table(name = "url_analysis_cache")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UrlAnalysisCacheEntity {

    @Id
    @Column(name = "url_hash", length = 64)
    private String urlHash;

    @Column(columnDefinition = "TEXT")
    private String url;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "vt_result", columnDefinition = "jsonb")
    private String vtResult;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gsb_result", columnDefinition = "jsonb")
    private String gsbResult;

    @Column(name = "cached_at")
    private LocalDateTime cachedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
}
