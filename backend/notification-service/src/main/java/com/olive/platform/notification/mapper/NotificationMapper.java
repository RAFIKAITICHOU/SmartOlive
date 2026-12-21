package com.olive.platform.notification.mapper;

import com.olive.platform.notification.dto.NotificationResponse;
import com.olive.platform.notification.entity.Notification;
import org.springframework.stereotype.Component;

@Component
public class NotificationMapper {

    public NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getRecipientId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getRelatedResourceId(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
