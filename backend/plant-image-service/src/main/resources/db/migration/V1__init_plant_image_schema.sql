CREATE TABLE parcels (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    region VARCHAR(100),
    olive_variety VARCHAR(100),
    area_hectares DOUBLE PRECISION,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_parcels_owner_id ON parcels (owner_id);

CREATE TABLE plant_images (
    id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL REFERENCES parcels (id) ON DELETE CASCADE,
    owner_id UUID NOT NULL,
    organ_type VARCHAR(32) NOT NULL,
    object_key VARCHAR(255) NOT NULL UNIQUE,
    mime_type VARCHAR(64) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    quality_status VARCHAR(32) NOT NULL,
    quality_score DOUBLE PRECISION,
    rejection_reason VARCHAR(255),
    captured_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_plant_images_owner_id ON plant_images (owner_id);
CREATE INDEX idx_plant_images_parcel_id ON plant_images (parcel_id);
