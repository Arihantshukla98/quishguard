-- V5: System metrics table
CREATE TABLE system_metrics (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    timestamp TIMESTAMP NOT NULL,
    cpu_percent DOUBLE PRECISION,
    ram_mb DOUBLE PRECISION,
    qr_on_screen BOOLEAN,
    source VARCHAR(30)
);
