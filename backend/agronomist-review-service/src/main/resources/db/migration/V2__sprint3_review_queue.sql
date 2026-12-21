ALTER TABLE agronomist_reviews
    ADD COLUMN image_id UUID,
    ADD COLUMN parcel_id UUID,
    ADD COLUMN owner_id UUID,
    ADD COLUMN original_prediction VARCHAR(64),
    ADD COLUMN calibrated_confidence DOUBLE PRECISION,
    ADD COLUMN model_version VARCHAR(64);

CREATE TABLE review_queue_items (
    diagnosis_id UUID PRIMARY KEY,
    image_id UUID NOT NULL,
    parcel_id UUID,
    owner_id UUID NOT NULL,
    diagnosis_status VARCHAR(32) NOT NULL,
    primary_disease VARCHAR(64),
    calibrated_confidence DOUBLE PRECISION,
    model_version VARCHAR(64),
    queue_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_review_queue_status ON review_queue_items (queue_status);

CREATE TABLE processed_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
