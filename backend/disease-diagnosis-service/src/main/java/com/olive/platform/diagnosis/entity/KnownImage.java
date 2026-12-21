package com.olive.platform.diagnosis.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "known_images")
public class KnownImage {

    @Id
    @Column(name = "image_id", nullable = false, updatable = false)
    private UUID imageId;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "object_key", nullable = false, length = 255)
    private String objectKey;

    @Column(name = "organ_type", nullable = false, length = 32)
    private String organType;

    @Column(name = "quality_status", nullable = false, length = 32)
    private String qualityStatus;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected KnownImage() {
    }

    public KnownImage(
            UUID imageId,
            UUID parcelId,
            UUID ownerId,
            String objectKey,
            String organType,
            String qualityStatus,
            Double qualityScore
    ) {
        this.imageId = imageId;
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.objectKey = objectKey;
        this.organType = organType;
        this.qualityStatus = qualityStatus;
        this.qualityScore = qualityScore;
    }

    @PrePersist
    void onCreate() {
        this.receivedAt = Instant.now();
    }

    public UUID getImageId() { return imageId; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public String getObjectKey() { return objectKey; }
    public String getOrganType() { return organType; }
    public String getQualityStatus() { return qualityStatus; }
    public Double getQualityScore() { return qualityScore; }
    public Instant getReceivedAt() { return receivedAt; }
}
