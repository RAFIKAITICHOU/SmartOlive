package com.olive.platform.review.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewQueueItemResponse(
        UUID diagnosisId,
        UUID imageId,
        UUID parcelId,
        UUID ownerId,
        String diagnosisStatus,
        String primaryDisease,
        Double calibratedConfidence,
        String modelVersion,
        String queueStatus,
        boolean uncertain,
        Instant createdAt
) {
}
