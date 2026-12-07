package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.QrFeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QrFeedbackRepository extends JpaRepository<QrFeedbackEntity, UUID> {
    List<QrFeedbackEntity> findBySessionId(UUID sessionId);
    long countByWasActuallyMaliciousTrue();
    long countByWasActuallyMaliciousFalse();
}
