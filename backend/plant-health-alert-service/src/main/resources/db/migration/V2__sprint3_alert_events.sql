ALTER TABLE plant_health_alerts
    ADD COLUMN severity_level VARCHAR(32),
    ADD COLUMN affected_area_pct DOUBLE PRECISION,
    ADD COLUMN confidence DOUBLE PRECISION,
    ADD COLUMN agronomist_comment VARCHAR(1000),
    ADD COLUMN acknowledged_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE processed_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
