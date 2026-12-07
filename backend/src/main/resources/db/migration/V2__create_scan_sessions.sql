-- V2: Scan sessions table
CREATE TABLE scan_sessions (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users(id),
    filename_original VARCHAR(500),
    file_type VARCHAR(20),
    pages_scanned INTEGER,
    qr_count INTEGER,
    overall_verdict VARCHAR(20),
    latency_ms BIGINT,
    scan_duration_ms BIGINT,
    source VARCHAR(20) DEFAULT 'WEB',
    created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_scan_sessions_user_id ON scan_sessions(user_id, created_at DESC);
