CREATE TABLE diagnoses (
    id UUID PRIMARY KEY,
    image_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL,
    primary_disease VARCHAR(64),
    calibrated_confidence DOUBLE PRECISION,
    detections_json TEXT,
    model_version VARCHAR(64),
    correlation_id VARCHAR(64),
    error_message VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_diagnoses_image_id ON diagnoses (image_id);
CREATE INDEX idx_diagnoses_owner_id ON diagnoses (owner_id);
CREATE INDEX idx_diagnoses_status ON diagnoses (status);
