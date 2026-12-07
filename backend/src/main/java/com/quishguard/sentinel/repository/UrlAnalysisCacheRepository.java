package com.quishguard.sentinel.repository;

import com.quishguard.sentinel.entity.UrlAnalysisCacheEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface UrlAnalysisCacheRepository extends JpaRepository<UrlAnalysisCacheEntity, String> {
    @Query("SELECT c FROM UrlAnalysisCacheEntity c WHERE c.urlHash = :urlHash AND c.expiresAt > :now")
    Optional<UrlAnalysisCacheEntity> findValidCache(String urlHash, LocalDateTime now);
}
