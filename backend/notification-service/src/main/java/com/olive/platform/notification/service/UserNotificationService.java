package com.olive.platform.notification.service;

import com.olive.platform.notification.dto.AlertCreatedEvent;
import com.olive.platform.notification.dto.DiagnosisCompletedEvent;
import com.olive.platform.notification.dto.NotificationResponse;
import com.olive.platform.notification.dto.ReviewRejectedEvent;
import com.olive.platform.notification.entity.Notification;
import com.olive.platform.notification.mapper.NotificationMapper;
import com.olive.platform.notification.repository.NotificationRepository;
import com.olive.platform.notification.security.AuthenticatedPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class UserNotificationService {

    private static final Logger log = LoggerFactory.getLogger(UserNotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    public UserNotificationService(
            NotificationRepository notificationRepository,
            NotificationMapper notificationMapper
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationMapper = notificationMapper;
    }

    @RabbitListener(queues = "${app.rabbitmq.diagnosis-completed-queue:notification.diagnosis.completed.queue}")
    @Transactional
    public void handleDiagnosisCompleted(DiagnosisCompletedEvent event) {
        if (event == null || event.eventId() == null || notificationRepository.existsByEventId(event.eventId())) {
            return;
        }
        boolean abstained = "ABSTAINED".equalsIgnoreCase(event.status());
        String title = abstained
                ? "Résultat IA incertain — contrôle agronome requis"
                : "Diagnostic IA provisoire disponible";
        String message = abstained
                ? "L'analyse automatique est incertaine pour votre photo. Un agronome va examiner le dossier."
                : "Suggestion IA provisoire : " + event.primaryDisease() + ". En attente de validation agronomique.";

        notificationRepository.save(new Notification(
                event.ownerId(),
                event.eventId(),
                "DIAGNOSIS_READY",
                title,
                message,
                event.diagnosisId()
        ));
        log.info("Created DIAGNOSIS_READY notification for ownerId={} diagnosisId={}", event.ownerId(), event.diagnosisId());
    }

    @RabbitListener(queues = "${app.rabbitmq.alert-created-queue:notification.alert.created.queue}")
    @Transactional
    public void handleAlertCreated(AlertCreatedEvent event) {
        if (event == null || event.eventId() == null || notificationRepository.existsByEventId(event.eventId())) {
            return;
        }
        String title = "Alerte phytosanitaire confirmée (" + event.priorityLevel() + ")";
        String message = "Un agronome a confirmé : " + event.disease()
                + (event.comment() != null && !event.comment().isBlank() ? " — " + event.comment() : "");

        notificationRepository.save(new Notification(
                event.ownerId(),
                event.eventId(),
                "ALERT_CONFIRMED",
                title,
                message,
                event.alertId()
        ));
        log.info("Created ALERT_CONFIRMED notification for ownerId={} alertId={}", event.ownerId(), event.alertId());
    }

    @RabbitListener(queues = "${app.rabbitmq.review-rejected-queue:notification.review.rejected.queue}")
    @Transactional
    public void handleReviewRejected(ReviewRejectedEvent event) {
        if (event == null || event.eventId() == null || notificationRepository.existsByEventId(event.eventId())) {
            return;
        }
        String title = "Diagnostic rejeté par l'agronome";
        String message = "L'agronome n'a pas confirmé la détection"
                + (event.comment() != null && !event.comment().isBlank() ? " : " + event.comment() : ". Une nouvelle photo est recommandée.");

        notificationRepository.save(new Notification(
                event.ownerId(),
                event.eventId(),
                "REVIEW_REJECTED",
                title,
                message,
                event.diagnosisId()
        ));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listMyNotifications(AuthenticatedPrincipal principal) {
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(principal.userId())
                .stream()
                .map(notificationMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnread(AuthenticatedPrincipal principal) {
        return notificationRepository.countByRecipientIdAndReadFalse(principal.userId());
    }

    @Transactional
    public NotificationResponse markRead(UUID notificationId, AuthenticatedPrincipal principal) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new NoSuchElementException("Notification not found: " + notificationId));
        if (!notification.getRecipientId().equals(principal.userId()) && !"ROLE_ADMIN".equals(principal.role())) {
            throw new AccessDeniedException("Cannot modify another user's notification");
        }
        notification.markAsRead();
        return notificationMapper.toResponse(notificationRepository.save(notification));
    }
}
