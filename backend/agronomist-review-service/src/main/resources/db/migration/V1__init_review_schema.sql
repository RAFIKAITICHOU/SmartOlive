CREATE TABLE agronomist_reviews (
    id UUID PRIMARY KEY,
    diagnosis_id UUID NOT NULL UNIQUE,
    agronomist_id UUID NOT NULL,
    decision VARCHAR(32) NOT NULL,
    corrected_disease VARCHAR(64),
    severity_level VARCHAR(32),
    affected_area_pct DOUBLE PRECISION,
    comment VARCHAR(1000),
    reviewed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_reviews_diagnosis_id ON agronomist_reviews (diagnosis_id);
CREATE INDEX idx_reviews_agronomist_id ON agronomist_reviews (agronomist_id);
