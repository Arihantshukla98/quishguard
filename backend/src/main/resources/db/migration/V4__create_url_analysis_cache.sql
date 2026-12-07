-- V4: URL analysis cache table
CREATE TABLE url_analysis_cache (
    url_hash VARCHAR(64) PRIMARY KEY,
    url TEXT,
    vt_result JSONB,
    gsb_result JSONB,
    cached_at TIMESTAMP,
    expires_at TIMESTAMP
);
