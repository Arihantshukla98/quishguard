-- V6: QR feedback table (for TP/FP tracking)
CREATE TABLE qr_feedback (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID REFERENCES scan_sessions(id),
    user_verdict VARCHAR(30),
    was_actually_malicious BOOLEAN,
    timestamp TIMESTAMP NOT NULL DEFAULT now()
);
