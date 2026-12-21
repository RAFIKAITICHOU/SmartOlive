package com.olive.platform.dataset.dto;

import java.time.Instant;
import java.util.UUID;

public record AnnotatedSampleResponse(
        UUID id,
        UUID imageId,
        UUID diagnosisId,
        UUID reviewId,
        UUID agronomistId,
        String originalPrediction,
        String correctedLabel,
        String modelVersion,
        Instant validatedAt
) {
}
