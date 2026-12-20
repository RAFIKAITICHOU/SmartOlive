package com.olive.platform.image.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "plant_images")
public class PlantImage {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "organ_type", nullable = false, length = 32)
    private String organType;

    @Column(name = "object_key", nullable = false, unique = true, length = 255)
    private String objectKey;

    @Column(name = "mime_type", nullable = false, length = 64)
    private String mimeType;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "quality_status", nullable = false, length = 32)
    private String qualityStatus;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "captured_at", nullable = false, updatable = false)
    private Instant capturedAt;

    protected PlantImage() {
    }

    public PlantImage(UUID parcelId, UUID ownerId, String organType, String objectKey, String mimeType, long fileSizeBytes, String qualityStatus) {
        this.id = UUID.randomUUID();
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.organType = organType;
        this.objectKey = objectKey;
        this.mimeType = mimeType;
        this.fileSizeBytes = fileSizeBytes;
        this.qualityStatus = qualityStatus;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.capturedAt == null) {
            this.capturedAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public String getOrganType() { return organType; }
    public String getObjectKey() { return objectKey; }
    public String getMimeType() { return mimeType; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public String getQualityStatus() { return qualityStatus; }
    public Double getQualityScore() { return qualityScore; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCapturedAt() { return capturedAt; }
}
