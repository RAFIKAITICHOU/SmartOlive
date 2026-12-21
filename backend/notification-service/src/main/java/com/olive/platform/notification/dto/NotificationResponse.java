package com.olive.platform.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID recipientId,
        String type,
        String title,
        String message,
        UUID relatedResourceId,
        boolean read,
        Instant createdAt
) {
}
