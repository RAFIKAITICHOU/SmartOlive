package com.olive.platform.review.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agronomist_reviews")
public class AgronomistReview {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "diagnosis_id", nullable = false, unique = true)
    private UUID diagnosisId;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "parcel_id")
    private UUID parcelId;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "agronomist_id", nullable = false)
    private UUID agronomistId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 32)
    private ReviewDecision decision;

    @Column(name = "original_prediction", length = 64)
    private String originalPrediction;

    @Column(name = "corrected_disease", length = 64)
    private String correctedDisease;

    @Column(name = "calibrated_confidence")
    private Double calibratedConfidence;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "severity_level", length = 32)
    private String severityLevel;

    @Column(name = "affected_area_pct")
    private Double affectedAreaPct;

    @Column(name = "comment", length = 1000)
    private String comment;

    @Column(name = "reviewed_at", nullable = false, updatable = false)
    private Instant reviewedAt;

    protected AgronomistReview() {
    }

    public AgronomistReview(
            UUID diagnosisId,
            UUID imageId,
            UUID parcelId,
            UUID ownerId,
            UUID agronomistId,
            ReviewDecision decision,
            String originalPrediction,
            String correctedDisease,
            Double calibratedConfidence,
            String modelVersion,
            String severityLevel,
            Double affectedAreaPct,
            String comment
    ) {
        this.id = UUID.randomUUID();
        this.diagnosisId = diagnosisId;
        this.imageId = imageId;
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.agronomistId = agronomistId;
        this.decision = decision;
        this.originalPrediction = originalPrediction;
        this.correctedDisease = correctedDisease;
        this.calibratedConfidence = calibratedConfidence;
        this.modelVersion = modelVersion;
        this.severityLevel = severityLevel;
        this.affectedAreaPct = affectedAreaPct;
        this.comment = comment;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.reviewedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getImageId() { return imageId; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public UUID getAgronomistId() { return agronomistId; }
    public ReviewDecision getDecision() { return decision; }
    public String getOriginalPrediction() { return originalPrediction; }
    public String getCorrectedDisease() { return correctedDisease; }
    public Double getCalibratedConfidence() { return calibratedConfidence; }
    public String getModelVersion() { return modelVersion; }
    public String getSeverityLevel() { return severityLevel; }
    public Double getAffectedAreaPct() { return affectedAreaPct; }
    public String getComment() { return comment; }
    public Instant getReviewedAt() { return reviewedAt; }
}
