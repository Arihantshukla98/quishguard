package com.quishguard.sentinel.service;

import com.quishguard.sentinel.entity.AuditLogEntity;
import com.quishguard.sentinel.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Privacy audit log service — records all capture events without storing content.
 * Required for IEEE reviewer privacy compliance analysis.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(String eventType, String details) {
        try {
            AuditLogEntity entry = AuditLogEntity.builder()
                .timestamp(LocalDateTime.now())
                .eventType(eventType)
                .details(details)
                .build();
            auditLogRepository.save(entry);
        } catch (Exception e) {
            // Audit log must never break the main flow
        }
    }

    public void log(String eventType) {
        log(eventType, null);
    }
}
