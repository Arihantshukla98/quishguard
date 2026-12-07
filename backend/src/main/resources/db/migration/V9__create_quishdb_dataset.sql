-- V9: QuishDB dataset — first dedicated quishing QR image dataset
CREATE TABLE quishdb_dataset (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    image_filename VARCHAR(255),
    decoded_url TEXT,
    label INTEGER,        -- 0 = benign, 1 = malicious
    source VARCHAR(50),   -- phishtank / known_safe / openphish
    created_at TIMESTAMP NOT NULL DEFAULT now()
);
