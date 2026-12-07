package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA Entity for system performance metrics — CPU/RAM tracking every 10s.
 */
@Entity
@Table(name = "system_metrics")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemMetricsEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "cpu_percent")
    private Double cpuPercent;

    @Column(name = "ram_mb")
    private Double ramMb;

    @Column(name = "qr_on_screen")
    private Boolean qrOnScreen;

    @Column(length = 30)
    private String source;
}
