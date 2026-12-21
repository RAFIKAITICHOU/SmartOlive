package com.olive.platform.alert.dto;

import java.time.Instant;
import java.util.UUID;

public record AlertResponse(
        UUID id,
        UUID reviewId,
        UUID diagnosisId,
        UUID parcelId,
        UUID ownerId,
        String disease,
        Double priorityScore,
        String priorityLevel,
        String severityLevel,
        Double affectedAreaPct,
        Double confidence,
        String agronomistComment,
        String status,
        Instant acknowledgedAt,
        Instant createdAt
) {
}
