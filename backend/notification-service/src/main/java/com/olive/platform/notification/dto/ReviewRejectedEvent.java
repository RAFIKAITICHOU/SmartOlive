package com.olive.platform.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewRejectedEvent(
        String eventId,
        String correlationId,
        String type,
        String version,
        Instant timestamp,
        UUID reviewId,
        UUID diagnosisId,
        UUID imageId,
        UUID parcelId,
        UUID ownerId,
        UUID agronomistId,
        String decision,
        String originalPrediction,
        String validatedDisease,
        Double calibratedConfidence,
        String severityLevel,
        Double affectedAreaPct,
        String modelVersion,
        String comment
) {
}
