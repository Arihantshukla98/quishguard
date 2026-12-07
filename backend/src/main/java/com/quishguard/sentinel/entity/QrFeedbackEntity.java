package com.quishguard.sentinel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA Entity for user feedback on QR verdicts — used for TPR/FPR calculation.
 */
@Entity
@Table(name = "qr_feedback")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QrFeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(name = "session_id", columnDefinition = "uuid")
    private UUID sessionId;

    @Column(name = "user_verdict", length = 30)
    private String userVerdict;

    @Column(name = "was_actually_malicious")
    private Boolean wasActuallyMalicious;

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
