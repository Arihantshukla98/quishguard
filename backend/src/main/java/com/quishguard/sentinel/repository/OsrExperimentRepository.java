package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.OsrExperimentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OsrExperimentRepository extends JpaRepository<OsrExperimentEntity, UUID> {
    List<OsrExperimentEntity> findByOverlayAppliedTrue();
    List<OsrExperimentEntity> findByScreenBrightness(String brightness);
    List<OsrExperimentEntity> findTop200ByOrderByTimestampDesc();
}
