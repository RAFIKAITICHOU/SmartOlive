package com.olive.platform.image.dto;

import com.olive.platform.image.entity.AntivirusStatus;
import com.olive.platform.image.entity.ImageQualityStatus;
import com.olive.platform.image.entity.OrganType;

import java.time.Instant;
import java.util.UUID;

public record PlantImageResponse(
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
}
