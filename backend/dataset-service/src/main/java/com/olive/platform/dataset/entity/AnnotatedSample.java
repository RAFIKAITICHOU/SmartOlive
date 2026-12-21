package com.olive.platform.dataset.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "annotated_samples")
public class AnnotatedSample {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    @Column(name = "diagnosis_id", nullable = false)
    private UUID diagnosisId;

    @Column(name = "review_id", nullable = false, unique = true)
    private UUID reviewId;

    @Column(name = "agronomist_id", nullable = false)
    private UUID agronomistId;

    @Column(name = "original_prediction", length = 64)
    private String originalPrediction;

    @Column(name = "corrected_label", nullable = false, length = 64)
    private String correctedLabel;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "validated_at", nullable = false, updatable = false)
    private Instant validatedAt;

    protected AnnotatedSample() {
    }

    public AnnotatedSample(UUID imageId, UUID diagnosisId, UUID reviewId, UUID agronomistId, String originalPrediction, String correctedLabel, String modelVersion) {
        this.id = UUID.randomUUID();
        this.imageId = imageId;
        this.diagnosisId = diagnosisId;
        this.reviewId = reviewId;
        this.agronomistId = agronomistId;
        this.originalPrediction = originalPrediction;
        this.correctedLabel = correctedLabel;
        this.modelVersion = modelVersion;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.validatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getImageId() { return imageId; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getReviewId() { return reviewId; }
    public UUID getAgronomistId() { return agronomistId; }
    public String getOriginalPrediction() { return originalPrediction; }
    public String getCorrectedLabel() { return correctedLabel; }
    public String getModelVersion() { return modelVersion; }
    public Instant getValidatedAt() { return validatedAt; }
}
