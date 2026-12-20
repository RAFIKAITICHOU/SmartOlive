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

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PlantHealthAlert() {
    }

    public PlantHealthAlert(UUID reviewId, UUID diagnosisId, UUID parcelId, UUID ownerId, String disease, String priorityLevel, String status) {
        this.id = UUID.randomUUID();
        this.reviewId = reviewId;
        this.diagnosisId = diagnosisId;
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.disease = disease;
        this.priorityLevel = priorityLevel;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getReviewId() { return reviewId; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public String getDisease() { return disease; }
    public String getPriorityLevel() { return priorityLevel; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
