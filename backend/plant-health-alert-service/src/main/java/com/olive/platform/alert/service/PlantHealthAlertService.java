package com.olive.platform.alert.service;

import com.olive.platform.alert.dto.AlertCreatedEvent;
import com.olive.platform.alert.dto.AlertResponse;
import com.olive.platform.alert.dto.ReviewConfirmedEvent;
import com.olive.platform.alert.entity.PlantHealthAlert;
import com.olive.platform.alert.entity.ProcessedEvent;
import com.olive.platform.alert.mapper.AlertMapper;
import com.olive.platform.alert.repository.PlantHealthAlertRepository;
import com.olive.platform.alert.repository.ProcessedEventRepository;
import com.olive.platform.alert.security.AuthenticatedPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class PlantHealthAlertService {

    private static final Logger log = LoggerFactory.getLogger(PlantHealthAlertService.class);

    private final PlantHealthAlertRepository alertRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final AlertMapper alertMapper;
    private final String exchange;
    private final String alertCreatedRoutingKey;

    public PlantHealthAlertService(
            PlantHealthAlertRepository alertRepository,
            ProcessedEventRepository processedEventRepository,
            RabbitTemplate rabbitTemplate,
            AlertMapper alertMapper,
            @Value("${app.rabbitmq.exchange:olive.events}") String exchange,
            @Value("${app.rabbitmq.routing-keys.alert-created:alert.created}") String alertCreatedRoutingKey
    ) {
        this.alertRepository = alertRepository;
        this.processedEventRepository = processedEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.alertMapper = alertMapper;
        this.exchange = exchange;
        this.alertCreatedRoutingKey = alertCreatedRoutingKey;
    }

    /**
     * RG03: Phytosanitary alerts are ONLY created upon receiving a human-validated review.confirmed event.
     */
    @RabbitListener(queues = "${app.rabbitmq.review-confirmed-queue:alert.review.confirmed.queue}")
    @Transactional
    public void handleReviewConfirmed(ReviewConfirmedEvent event) {
        if (event == null || event.eventId() == null) {
            return;
        }
        if (processedEventRepository.existsById(event.eventId())) {
            log.debug("Ignoring duplicate review.confirmed eventId={}", event.eventId());
            return;
        }
        if (!"CONFIRMED".equalsIgnoreCase(event.decision()) && !"CORRECTED".equalsIgnoreCase(event.decision())) {
            log.warn("Refusing alert creation for non-confirmed decision={}", event.decision());
            processedEventRepository.save(new ProcessedEvent(event.eventId(), "review.confirmed"));
            return;
        }

        if (!alertRepository.existsByReviewId(event.reviewId())) {
            PriorityResult priority = computePriority(
                    event.severityLevel(),
                    event.affectedAreaPct(),
                    event.calibratedConfidence()
            );

            UUID parcelId = event.parcelId() != null ? event.parcelId() : event.diagnosisId();
            String disease = (event.validatedDisease() != null && !event.validatedDisease().isBlank())
                    ? event.validatedDisease()
                    : "unknown_disease";

            PlantHealthAlert alert = new PlantHealthAlert(
                    event.reviewId(),
                    event.diagnosisId(),
                    parcelId,
                    event.ownerId(),
                    disease,
                    priority.score(),
                    priority.level(),
                    event.severityLevel(),
                    event.affectedAreaPct(),
                    event.calibratedConfidence(),
                    event.comment()
            );
            PlantHealthAlert saved = alertRepository.save(alert);

            AlertCreatedEvent createdEvent = new AlertCreatedEvent(
                    UUID.randomUUID().toString(),
                    event.correlationId(),
                    "alert.created",
                    "1.0",
                    Instant.now(),
                    saved.getId(),
                    saved.getReviewId(),
                    saved.getDiagnosisId(),
                    saved.getParcelId(),
                    saved.getOwnerId(),
                    saved.getDisease(),
                    saved.getPriorityScore(),
                    saved.getPriorityLevel(),
                    saved.getAgronomistComment()
            );
            rabbitTemplate.convertAndSend(exchange, alertCreatedRoutingKey, createdEvent);
            log.info("Created phytosanitary alertId={} priority={} for reviewId={}",
                    saved.getId(), saved.getPriorityLevel(), event.reviewId());
        }
        processedEventRepository.save(new ProcessedEvent(event.eventId(), "review.confirmed"));
    }

    /**
     * EF14: priority = severity x surface x confidence when all available; otherwise expert severity fallback.
     */
    public PriorityResult computePriority(String severityLevel, Double affectedAreaPct, Double confidence) {
        double sevWeight = severityWeight(severityLevel);
        if (severityLevel != null && affectedAreaPct != null && confidence != null) {
            double areaFactor = Math.max(0.0, Math.min(1.0, affectedAreaPct / 100.0));
            double confFactor = Math.max(0.0, Math.min(1.0, confidence));
            double rawScore = sevWeight * areaFactor * confFactor;
            double rounded = Math.round(rawScore * 1000.0) / 1000.0;
            String level;
            if (rounded >= 0.50) {
                level = "CRITICAL";
            } else if (rounded >= 0.25) {
                level = "HIGH";
            } else if (rounded >= 0.10) {
                level = "MEDIUM";
            } else {
                level = "LOW";
            }
            return new PriorityResult(rounded, level);
        }
        String fallbackLevel = (severityLevel != null && !severityLevel.isBlank())
                ? severityLevel.trim().toUpperCase()
                : "MEDIUM";
        return new PriorityResult(sevWeight, fallbackLevel);
    }

    private double severityWeight(String severityLevel) {
        if (severityLevel == null) {
            return 0.50;
        }
        return switch (severityLevel.trim().toUpperCase()) {
            case "CRITICAL" -> 1.0;
            case "HIGH" -> 0.75;
            case "MEDIUM" -> 0.50;
            case "LOW" -> 0.25;
            default -> 0.50;
        };
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> listAlerts(AuthenticatedPrincipal principal, UUID parcelId) {
        List<PlantHealthAlert> alerts = isPrivileged(principal)
                ? alertRepository.findAllByOrderByCreatedAtDesc()
                : alertRepository.findByOwnerIdOrderByCreatedAtDesc(principal.userId());
        return alerts.stream()
                .filter(a -> parcelId == null || parcelId.equals(a.getParcelId()))
                .map(alertMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AlertResponse getAlert(UUID alertId, AuthenticatedPrincipal principal) {
        PlantHealthAlert alert = getAuthorizedAlert(alertId, principal);
        return alertMapper.toResponse(alert);
    }

    @Transactional
    public AlertResponse acknowledgeAlert(UUID alertId, AuthenticatedPrincipal principal) {
        PlantHealthAlert alert = getAuthorizedAlert(alertId, principal);
        alert.acknowledge();
        return alertMapper.toResponse(alertRepository.save(alert));
    }

    private PlantHealthAlert getAuthorizedAlert(UUID alertId, AuthenticatedPrincipal principal) {
        PlantHealthAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new NoSuchElementException("Alert not found: " + alertId));
        if (!isPrivileged(principal) && !alert.getOwnerId().equals(principal.userId())) {
            throw new AccessDeniedException("You do not have access to this alert");
        }
        return alert;
    }

    private boolean isPrivileged(AuthenticatedPrincipal principal) {
        return "ROLE_ADMIN".equals(principal.role()) || "ROLE_AGRONOMIST".equals(principal.role());
    }

    public record PriorityResult(double score, String level) {
    }
}
