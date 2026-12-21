package com.olive.platform.review.dto;

import com.olive.platform.review.entity.ReviewDecision;

import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        UUID diagnosisId,
        UUID imageId,
        UUID parcelId,
        UUID ownerId,
        UUID agronomistId,
        ReviewDecision decision,
        String originalPrediction,
        String correctedDisease,
        Double calibratedConfidence,
        String modelVersion,
        String severityLevel,
        Double affectedAreaPct,
        String comment,
        Instant reviewedAt
) {
}
