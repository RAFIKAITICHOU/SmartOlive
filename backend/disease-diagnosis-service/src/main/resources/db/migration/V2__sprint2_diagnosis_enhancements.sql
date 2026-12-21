ALTER TABLE diagnoses
    ADD COLUMN parcel_id UUID,
    ADD COLUMN object_key VARCHAR(255),
    ADD COLUMN organ_type VARCHAR(32),
    ADD COLUMN idempotency_key VARCHAR(128),
    ADD COLUMN abstention_reason VARCHAR(500),
    ADD COLUMN inference_time_ms BIGINT,
    ADD COLUMN calibrated BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN provisional_warning VARCHAR(500);

CREATE UNIQUE INDEX uq_diagnoses_owner_idempotency
    ON diagnoses (owner_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE known_images (
    image_id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    object_key VARCHAR(255) NOT NULL,
    organ_type VARCHAR(32) NOT NULL,
    quality_status VARCHAR(32) NOT NULL,
    quality_score DOUBLE PRECISION,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_known_images_owner_id ON known_images (owner_id);

CREATE TABLE processed_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
