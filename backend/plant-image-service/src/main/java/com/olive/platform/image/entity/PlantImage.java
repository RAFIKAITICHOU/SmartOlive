package com.olive.platform.image.entity;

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
@Table(name = "plant_images")
public class PlantImage {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "organ_type", nullable = false, length = 32)
    private OrganType organType;

    @Column(name = "object_key", nullable = false, unique = true, length = 255)
    private String objectKey;

    @Column(name = "mime_type", nullable = false, length = 64)
    private String mimeType;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "width")
    private Integer width;

    @Column(name = "height")
    private Integer height;

    @Column(name = "blur_score")
    private Double blurScore;

    @Column(name = "brightness_score")
    private Double brightnessScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "antivirus_status", nullable = false, length = 32)
    private AntivirusStatus antivirusStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_status", nullable = false, length = 32)
    private ImageQualityStatus qualityStatus;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "captured_at", nullable = false, updatable = false)
    private Instant capturedAt;

    protected PlantImage() {
    }

    public PlantImage(
            UUID id,
            UUID parcelId,
            UUID ownerId,
            OrganType organType,
            String objectKey,
            String mimeType,
            long fileSizeBytes,
            Integer width,
            Integer height,
            Double blurScore,
            Double brightnessScore,
            AntivirusStatus antivirusStatus,
            ImageQualityStatus qualityStatus,
            Double qualityScore,
            String rejectionReason,
            Instant capturedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.organType = organType;
        this.objectKey = objectKey;
        this.mimeType = mimeType;
        this.fileSizeBytes = fileSizeBytes;
        this.width = width;
        this.height = height;
        this.blurScore = blurScore;
        this.brightnessScore = brightnessScore;
        this.antivirusStatus = antivirusStatus;
        this.qualityStatus = qualityStatus;
        this.qualityScore = qualityScore;
        this.rejectionReason = rejectionReason;
        this.capturedAt = capturedAt != null ? capturedAt : Instant.now();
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
    public OrganType getOrganType() { return organType; }
    public String getObjectKey() { return objectKey; }
    public String getMimeType() { return mimeType; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public Double getBlurScore() { return blurScore; }
    public Double getBrightnessScore() { return brightnessScore; }
    public AntivirusStatus getAntivirusStatus() { return antivirusStatus; }
    public ImageQualityStatus getQualityStatus() { return qualityStatus; }
    public Double getQualityScore() { return qualityScore; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCapturedAt() { return capturedAt; }
}
