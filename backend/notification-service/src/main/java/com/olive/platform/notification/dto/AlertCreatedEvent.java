package com.olive.platform.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record AlertCreatedEvent(
        String eventId,
        String correlationId,
        String type,
        String version,
        Instant timestamp,
        UUID alertId,
        UUID reviewId,
        UUID diagnosisId,
        UUID parcelId,
        UUID ownerId,
        String disease,
        Double priorityScore,
        String priorityLevel,
        String comment
) {
}
