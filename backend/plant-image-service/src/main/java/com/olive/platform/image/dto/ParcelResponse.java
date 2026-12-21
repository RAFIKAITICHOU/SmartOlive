package com.olive.platform.image.dto;

import java.time.Instant;
import java.util.UUID;

public record ParcelResponse(
        UUID id,
        UUID ownerId,
        String name,
        String region,
        String oliveVariety,
        Double areaHectares,
        Instant createdAt
) {
}
