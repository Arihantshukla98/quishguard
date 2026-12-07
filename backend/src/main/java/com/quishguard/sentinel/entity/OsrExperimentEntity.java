package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA Entity for OSR experiment data — Novel Contribution 2.
 * Tracks overlay opacity × screen brightness → suppression effectiveness.
 */
@Entity
@Table(name = "osr_experiments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OsrExperimentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "overlay_opacity")
    private Integer overlayOpacity;

    @Column(name = "screen_brightness", length = 20)
    private String screenBrightness;

    @Column(name = "threat_score")
    private Integer threatScore;

    @Column(length = 20)
    private String verdict;

    @Column(name = "overlay_applied")
    private Boolean overlayApplied;
}
