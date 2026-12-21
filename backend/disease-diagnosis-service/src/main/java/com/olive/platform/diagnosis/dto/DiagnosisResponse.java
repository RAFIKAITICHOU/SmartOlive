package com.olive.platform.diagnosis.dto;

import com.olive.platform.diagnosis.entity.DiagnosisStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DiagnosisResponse(
        UUID id,
        UUID imageId,
        UUID parcelId,
        UUID ownerId,
        DiagnosisStatus status,
        String primaryDisease,
        Double calibratedConfidence,
        boolean calibrated,
        List<DetectionDto> detections,
        String modelVersion,
        String abstentionReason,
        String errorMessage,
        String provisionalWarning,
        Long inferenceTimeMs,
        String correlationId,
        Instant createdAt,
        Instant updatedAt
) {
}
