CREATE TABLE plant_health_alerts (
    id UUID PRIMARY KEY,
    review_id UUID NOT NULL UNIQUE,
    diagnosis_id UUID NOT NULL,
    parcel_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    disease VARCHAR(64) NOT NULL,
    priority_score DOUBLE PRECISION,
    priority_level VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_alerts_owner_id ON plant_health_alerts (owner_id);
CREATE INDEX idx_alerts_parcel_id ON plant_health_alerts (parcel_id);
