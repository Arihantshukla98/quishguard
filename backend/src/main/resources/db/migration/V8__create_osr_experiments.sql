-- V8: OSR experiments for Novel Contribution 2
CREATE TABLE osr_experiments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    timestamp TIMESTAMP NOT NULL,
    overlay_opacity INTEGER,
    screen_brightness VARCHAR(20),
    threat_score INTEGER,
    verdict VARCHAR(20),
    overlay_applied BOOLEAN
);
