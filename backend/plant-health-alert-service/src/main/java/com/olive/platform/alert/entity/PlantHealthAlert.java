package com.olive.platform.alert.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "plant_health_alerts")
public class PlantHealthAlert {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "review_id", nullable = false, unique = true)
    private UUID reviewId;

    @Column(name = "diagnosis_id", nullable = false)
    private UUID diagnosisId;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "disease", nullable = false, length = 64)
    private String disease;

    @Column(name = "priority_score")
    private Double priorityScore;

    @Column(name = "priority_level", nullable = false, length = 32)
    private String priorityLevel;

    @Column(name = "severity_level", length = 32)
    private String severityLevel;

    @Column(name = "affected_area_pct")
    private Double affectedAreaPct;

    @Column(name = "confidence")
    private Double confidence;

    @Column(name = "agronomist_comment", length = 1000)
    private String agronomistComment;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PlantHealthAlert() {
    }

    public PlantHealthAlert(
            UUID reviewId,
            UUID diagnosisId,
            UUID parcelId,
            UUID ownerId,
            String disease,
            Double priorityScore,
            String priorityLevel,
            String severityLevel,
            Double affectedAreaPct,
            Double confidence,
            String agronomistComment
    ) {
        this.id = UUID.randomUUID();
        this.reviewId = reviewId;
        this.diagnosisId = diagnosisId;
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.disease = disease;
        this.priorityScore = priorityScore;
        this.priorityLevel = priorityLevel;
        this.severityLevel = severityLevel;
        this.affectedAreaPct = affectedAreaPct;
        this.confidence = confidence;
        this.agronomistComment = agronomistComment;
        this.status = "ACTIVE";
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.createdAt = Instant.now();
    }

    public void acknowledge() {
        this.status = "ACKNOWLEDGED";
        this.acknowledgedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getReviewId() { return reviewId; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public String getDisease() { return disease; }
    public Double getPriorityScore() { return priorityScore; }
    public String getPriorityLevel() { return priorityLevel; }
    public String getSeverityLevel() { return severityLevel; }
    public Double getAffectedAreaPct() { return affectedAreaPct; }
    public Double getConfidence() { return confidence; }
    public String getAgronomistComment() { return agronomistComment; }
    public String getStatus() { return status; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
