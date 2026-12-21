package com.olive.platform.image.dto;

import com.olive.platform.image.entity.AntivirusStatus;
import com.olive.platform.image.entity.ImageQualityStatus;

public record ImageQualityReport(
        ImageQualityStatus status,
        String detectedMimeType,
        Integer width,
        Integer height,
        Double blurScore,
        Double brightnessScore,
        AntivirusStatus antivirusStatus,
        double qualityScore,
        String rejectionReason
) {
    public boolean isValid() {
        return status == ImageQualityStatus.VALID;
    }
}
