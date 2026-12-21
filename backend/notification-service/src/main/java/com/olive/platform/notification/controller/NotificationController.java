package com.olive.platform.notification.controller;

import com.olive.platform.notification.dto.NotificationResponse;
import com.olive.platform.notification.dto.ServiceStatusResponse;
import com.olive.platform.notification.security.AuthenticatedPrincipal;
import com.olive.platform.notification.service.NotificationSummaryService;
import com.olive.platform.notification.service.UserNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
@Tag(name = "Notification Service", description = "Event-driven in-app notifications and read tracking (EF15)")
public class NotificationController {

    private final NotificationSummaryService summaryService;
    private final UserNotificationService userNotificationService;

    public NotificationController(
            NotificationSummaryService summaryService,
            UserNotificationService userNotificationService
    ) {
        this.summaryService = summaryService;
        this.userNotificationService = userNotificationService;
    }

    @GetMapping("/status")
    @Operation(summary = "Verify authenticated access and persistence status for notification-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }

    @GetMapping
    @Operation(summary = "List notifications for the authenticated user")
    public ResponseEntity<List<NotificationResponse>> listNotifications(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(userNotificationService.listMyNotifications(principal));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Count unread notifications for the authenticated user")
    public ResponseEntity<Map<String, Long>> unreadCount(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(Map.of("unreadCount", userNotificationService.countUnread(principal)));
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a notification as read")
    public ResponseEntity<NotificationResponse> markRead(
            @PathVariable UUID notificationId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(userNotificationService.markRead(notificationId, principal));
    }
}
