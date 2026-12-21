package com.olive.platform.review.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "review_queue_items")
public class ReviewQueueItem {

    @Id
    @Column(name = "diagnosis_id", nullable = false, updatable = false)
    private UUID diagnosisId;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    @Column(name = "parcel_id")
    private UUID parcelId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "diagnosis_status", nullable = false, length = 32)
    private String diagnosisStatus;

    @Column(name = "primary_disease", length = 64)
    private String primaryDisease;

    @Column(name = "calibrated_confidence")
    private Double calibratedConfidence;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "queue_status", nullable = false, length = 32)
    private String queueStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ReviewQueueItem() {
    }

    public ReviewQueueItem(
            UUID diagnosisId,
            UUID imageId,
            UUID parcelId,
            UUID ownerId,
            String diagnosisStatus,
            String primaryDisease,
            Double calibratedConfidence,
            String modelVersion
    ) {
        this.diagnosisId = diagnosisId;
        this.imageId = imageId;
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.diagnosisStatus = diagnosisStatus;
        this.primaryDisease = primaryDisease;
        this.calibratedConfidence = calibratedConfidence;
        this.modelVersion = modelVersion;
        this.queueStatus = "PENDING_REVIEW";
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void markReviewed() {
        this.queueStatus = "REVIEWED";
    }

    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getImageId() { return imageId; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public String getDiagnosisStatus() { return diagnosisStatus; }
    public String getPrimaryDisease() { return primaryDisease; }
    public Double getCalibratedConfidence() { return calibratedConfidence; }
    public String getModelVersion() { return modelVersion; }
    public String getQueueStatus() { return queueStatus; }
    public Instant getCreatedAt() { return createdAt; }
}
