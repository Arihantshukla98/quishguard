-- V3: QR results table
CREATE TABLE qr_results (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES scan_sessions(id),
    page_number INTEGER,
    decoded_url TEXT,
    threat_score INTEGER,
    ml_score DOUBLE PRECISION,
    verdict VARCHAR(20),
    domain_age_days INTEGER,
    ssl_valid BOOLEAN,
    gsb_result VARCHAR(30),
    virustotal_summary VARCHAR(100),
    static_flags JSONB,
    ablation_config VARCHAR(30),
    created_at TIMESTAMP NOT NULL DEFAULT now()
);
