package com.olive.platform.diagnosis.dto;

import java.time.Instant;
import java.util.UUID;

public record ImageUploadedEvent(
        String eventId,
        String correlationId,
        String type,
        String version,
        Instant timestamp,
        UUID imageId,
        UUID parcelId,
        UUID ownerId,
        String objectKey,
        String organType,
        String qualityStatus,
        Double qualityScore
) {
}
