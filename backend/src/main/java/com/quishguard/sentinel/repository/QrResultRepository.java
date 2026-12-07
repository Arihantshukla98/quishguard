package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.QrResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QrResultRepository extends JpaRepository<QrResultEntity, UUID> {
    List<QrResultEntity> findBySessionId(UUID sessionId);
    List<QrResultEntity> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
    long countByVerdict(String verdict);
    long countBySessionIdAndVerdict(UUID sessionId, String verdict);
}
