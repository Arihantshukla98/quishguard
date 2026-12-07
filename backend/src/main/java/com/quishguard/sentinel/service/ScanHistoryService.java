package com.quishguard.sentinel.service;

import com.quishguard.sentinel.dto.ScanHistoryDto;
import com.quishguard.sentinel.entity.ScanSessionEntity;
import com.quishguard.sentinel.repository.ScanSessionRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Scan history service — fetches last 5 sessions for authenticated user.
 */
@Service
public class ScanHistoryService {

    private final ScanSessionRepository sessionRepository;

    public ScanHistoryService(ScanSessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    public List<ScanHistoryDto> getHistory(String userId) {
        return sessionRepository
            .findTop5ByUserIdOrderByCreatedAtDesc(UUID.fromString(userId))
            .stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }

    public List<ScanHistoryDto> getAnonymousHistory() {
        return sessionRepository
            .findTop5ByUserIdIsNullOrderByCreatedAtDesc()
            .stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }

    private ScanHistoryDto toDto(ScanSessionEntity s) {
        return new ScanHistoryDto(
            s.getId().toString(),
            s.getFilenameOriginal(),
            s.getFileType(),
            s.getQrCount(),
            s.getOverallVerdict(),
            s.getLatencyMs(),
            s.getCreatedAt() != null ? s.getCreatedAt().toString() : null
        );
    }
}
