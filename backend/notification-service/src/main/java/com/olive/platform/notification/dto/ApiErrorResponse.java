package com.olive.platform.notification.dto;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String error,
        String message,
        String path,
        String correlationId,
        Map<String, String> errors
) {
}
