package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.QuishDbDatasetEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface QuishDbDatasetRepository extends JpaRepository<QuishDbDatasetEntity, UUID> {
    long countByLabel(int label);
    long countBySource(String source);
}
