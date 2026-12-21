package com.olive.platform.diagnosis.dto;

import java.time.Instant;
import java.util.UUID;

public record DiagnosisResultEvent(
        String eventId,
        String correlationId,
        String type,
        String version,
        Instant timestamp,
        UUID diagnosisId,
        UUID imageId,
        UUID parcelId,
        UUID ownerId,
        String status,
        String primaryDisease,
        Double calibratedConfidence,
        String modelVersion,
        String errorMessage
) {
}
