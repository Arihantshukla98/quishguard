package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.ScanSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ScanSessionRepository extends JpaRepository<ScanSessionEntity, UUID> {
    List<ScanSessionEntity> findTop5ByUserIdOrderByCreatedAtDesc(UUID userId);
    List<ScanSessionEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<ScanSessionEntity> findTop5ByUserIdIsNullOrderByCreatedAtDesc();
}
