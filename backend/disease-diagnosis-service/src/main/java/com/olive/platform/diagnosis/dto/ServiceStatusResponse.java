package com.olive.platform.diagnosis.dto;

import java.time.Instant;

public record ServiceStatusResponse(
        String service,
        String status,
        long totalRecords,
        String requestedByRole,
        Instant timestamp
) {
}
