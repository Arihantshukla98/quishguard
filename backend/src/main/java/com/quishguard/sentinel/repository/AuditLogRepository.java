package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, UUID> {
    List<AuditLogEntity> findTop100ByOrderByTimestampDesc();
    List<AuditLogEntity> findByTimestampAfter(LocalDateTime after);
    List<AuditLogEntity> findByEventType(String eventType);
}
