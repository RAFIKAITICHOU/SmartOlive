CREATE TABLE annotated_samples (
    id UUID PRIMARY KEY,
    image_id UUID NOT NULL,
    diagnosis_id UUID NOT NULL,
    review_id UUID NOT NULL UNIQUE,
    agronomist_id UUID NOT NULL,
    original_prediction VARCHAR(64),
    corrected_label VARCHAR(64) NOT NULL,
    model_version VARCHAR(64),
    validated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_dataset_corrected_label ON annotated_samples (corrected_label);
