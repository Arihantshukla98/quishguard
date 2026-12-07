package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.SystemMetricsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface SystemMetricsRepository extends JpaRepository<SystemMetricsEntity, UUID> {
    List<SystemMetricsEntity> findByTimestampAfterOrderByTimestampAsc(LocalDateTime after);
    List<SystemMetricsEntity> findTop100ByOrderByTimestampDesc();
}
