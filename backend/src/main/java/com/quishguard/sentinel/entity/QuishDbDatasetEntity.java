package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA Entity for QuishDB dataset — first dedicated quishing QR image dataset.
 * Major paper contribution: ground-truth labeled QR images.
 */
@Entity
@Table(name = "quishdb_dataset")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuishDbDatasetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(name = "image_filename", length = 255)
    private String imageFilename;

    @Column(name = "decoded_url", columnDefinition = "TEXT")
    private String decodedUrl;

    @Column
    private Integer label;  // 0 = benign, 1 = malicious

    @Column(length = 50)
    private String source;  // phishtank / known_safe / openphish

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
