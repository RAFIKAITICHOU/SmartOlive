package com.olive.platform.diagnosis.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "diagnoses")
public class Diagnosis {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private DiagnosisStatus status;

    @Column(name = "primary_disease", length = 64)
    private String primaryDisease;

    @Column(name = "calibrated_confidence")
    private Double calibratedConfidence;

    @Column(name = "detections_json", columnDefinition = "TEXT")
    private String detectionsJson;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Diagnosis() {
    }

    public Diagnosis(UUID imageId, UUID ownerId, DiagnosisStatus status, String correlationId) {
        this.id = UUID.randomUUID();
        this.imageId = imageId;
        this.ownerId = ownerId;
        this.status = status;
        this.correlationId = correlationId;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getImageId() { return imageId; }
    public UUID getOwnerId() { return ownerId; }
    public DiagnosisStatus getStatus() { return status; }
    public String getPrimaryDisease() { return primaryDisease; }
    public Double getCalibratedConfidence() { return calibratedConfidence; }
    public String getModelVersion() { return modelVersion; }
    public Instant getCreatedAt() { return createdAt; }
}
