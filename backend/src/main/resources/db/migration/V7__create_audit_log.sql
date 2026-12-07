-- V7: Audit log for privacy compliance
CREATE TABLE audit_log (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    timestamp TIMESTAMP NOT NULL,
    event_type VARCHAR(50),
    details TEXT
);
