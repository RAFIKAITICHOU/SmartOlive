package com.olive.platform.review.service;

import com.olive.platform.review.dto.DiagnosisResultEvent;
import com.olive.platform.review.dto.ReviewDecisionRequest;
import com.olive.platform.review.dto.ReviewEvent;
import com.olive.platform.review.dto.ReviewQueueItemResponse;
import com.olive.platform.review.dto.ReviewResponse;
import com.olive.platform.review.entity.AgronomistReview;
import com.olive.platform.review.entity.ProcessedEvent;
import com.olive.platform.review.entity.ReviewDecision;
import com.olive.platform.review.entity.ReviewQueueItem;
import com.olive.platform.review.exception.DuplicateReviewException;
import com.olive.platform.review.exception.ResourceNotFoundException;
import com.olive.platform.review.mapper.ReviewMapper;
import com.olive.platform.review.repository.AgronomistReviewRepository;
import com.olive.platform.review.repository.ProcessedEventRepository;
import com.olive.platform.review.repository.ReviewQueueItemRepository;
import com.olive.platform.review.security.AuthenticatedPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AgronomistReviewService {

    private static final Logger log = LoggerFactory.getLogger(AgronomistReviewService.class);
    private static final Set<String> ALLOWED_SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> ALLOWED_DISEASE_CLASSES = Set.of(
            "peacock_spot",
            "aculus",
            "tuberculosis",
            "psyllid",
            "black_scale",
            "anthracnose",
            "olive_fly",
            "healthy"
    );

    private final AgronomistReviewRepository reviewRepository;
    private final ReviewQueueItemRepository queueRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ReviewMapper reviewMapper;
    private final String exchange;
    private final String confirmedRoutingKey;
    private final String correctedRoutingKey;
    private final String rejectedRoutingKey;

    public AgronomistReviewService(
            AgronomistReviewRepository reviewRepository,
            ReviewQueueItemRepository queueRepository,
            ProcessedEventRepository processedEventRepository,
            RabbitTemplate rabbitTemplate,
            ReviewMapper reviewMapper,
            @Value("${app.rabbitmq.exchange:olive.events}") String exchange,
            @Value("${app.rabbitmq.routing-keys.review-confirmed:review.confirmed}") String confirmedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.review-corrected:review.corrected}") String correctedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.review-rejected:review.rejected}") String rejectedRoutingKey
    ) {
        this.reviewRepository = reviewRepository;
        this.queueRepository = queueRepository;
        this.processedEventRepository = processedEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.reviewMapper = reviewMapper;
        this.exchange = exchange;
        this.confirmedRoutingKey = confirmedRoutingKey;
        this.correctedRoutingKey = correctedRoutingKey;
        this.rejectedRoutingKey = rejectedRoutingKey;
    }

    @RabbitListener(queues = "${app.rabbitmq.diagnosis-completed-queue:review.diagnosis.completed.queue}")
    @Transactional
    public void handleDiagnosisCompleted(DiagnosisResultEvent event) {
        if (event == null || event.eventId() == null) {
            return;
        }
        if (processedEventRepository.existsById(event.eventId())) {
            log.debug("Ignoring duplicate diagnosis.completed eventId={}", event.eventId());
            return;
        }

        if (!queueRepository.existsById(event.diagnosisId())) {
            ReviewQueueItem item = new ReviewQueueItem(
                    event.diagnosisId(),
                    event.imageId(),
                    event.parcelId(),
                    event.ownerId(),
                    event.status(),
                    event.primaryDisease(),
                    event.calibratedConfidence(),
                    event.modelVersion()
            );
            queueRepository.save(item);
            log.info("Queued diagnosisId={} (status={}) for agronomist validation",
                    event.diagnosisId(), event.status());
        }
        processedEventRepository.save(new ProcessedEvent(event.eventId(), "diagnosis.completed"));
    }

    @Transactional(readOnly = true)
    public List<ReviewQueueItemResponse> listPendingQueue() {
        return queueRepository.findByQueueStatusOrderByCreatedAtAsc("PENDING_REVIEW")
                .stream()
                .map(reviewMapper::toQueueResponse)
                // Prioritize uncertain / ABSTAINED diagnoses first (EF11)
                .sorted(Comparator.comparing(ReviewQueueItemResponse::uncertain).reversed()
                        .thenComparing(ReviewQueueItemResponse::createdAt))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> listAllReviews() {
        return reviewRepository.findAllByOrderByReviewedAtDesc()
                .stream()
                .map(reviewMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReviewResponse getReviewByDiagnosisId(UUID diagnosisId) {
        AgronomistReview review = reviewRepository.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found for diagnosisId=" + diagnosisId));
        return reviewMapper.toResponse(review);
    }

    @Transactional
    public ReviewResponse submitDecision(
            UUID diagnosisId,
            ReviewDecisionRequest request,
            AuthenticatedPrincipal agronomist,
            String correlationId
    ) {
        if (reviewRepository.existsByDiagnosisId(diagnosisId)) {
            throw new DuplicateReviewException("Diagnosis has already been reviewed: " + diagnosisId);
        }

        ReviewQueueItem queueItem = queueRepository.findById(diagnosisId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Diagnosis not found in validation queue: " + diagnosisId));

        if (request.decision() == ReviewDecision.CORRECTED) {
            if (request.correctedDisease() == null || request.correctedDisease().isBlank()) {
                throw new IllegalArgumentException("correctedDisease is required when decision is CORRECTED");
            }
            String normalizedDisease = request.correctedDisease().trim().toLowerCase();
            if (!ALLOWED_DISEASE_CLASSES.contains(normalizedDisease)) {
                throw new IllegalArgumentException(
                        "correctedDisease must be one of: " + String.join(", ", ALLOWED_DISEASE_CLASSES));
            }
        }

        String normalizedSeverity = null;
        if (request.severityLevel() != null && !request.severityLevel().isBlank()) {
            normalizedSeverity = request.severityLevel().trim().toUpperCase();
            if (!ALLOWED_SEVERITIES.contains(normalizedSeverity)) {
                throw new IllegalArgumentException("severityLevel must be one of LOW, MEDIUM, HIGH, CRITICAL");
            }
        }

        String validatedDisease = request.decision() == ReviewDecision.CORRECTED
                ? request.correctedDisease().trim()
                : queueItem.getPrimaryDisease();

        AgronomistReview review = new AgronomistReview(
                diagnosisId,
                queueItem.getImageId(),
                queueItem.getParcelId(),
                queueItem.getOwnerId(),
                agronomist.userId(),
                request.decision(),
                queueItem.getPrimaryDisease(),
                request.decision() == ReviewDecision.CORRECTED ? validatedDisease : null,
                queueItem.getCalibratedConfidence(),
                queueItem.getModelVersion(),
                normalizedSeverity,
                request.affectedAreaPct(),
                request.comment() != null ? request.comment().trim() : null
        );
        AgronomistReview saved = reviewRepository.save(review);

        queueItem.markReviewed();
        queueRepository.save(queueItem);

        String resolvedCorrelation = (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : UUID.randomUUID().toString();

        publishDecisionEvents(saved, validatedDisease, resolvedCorrelation);
        return reviewMapper.toResponse(saved);
    }

    private void publishDecisionEvents(AgronomistReview review, String validatedDisease, String correlationId) {
        if (review.getDecision() == ReviewDecision.CONFIRMED || review.getDecision() == ReviewDecision.CORRECTED) {
            ReviewEvent confirmedEvent = buildEvent(review, "review.confirmed", validatedDisease, correlationId);
            rabbitTemplate.convertAndSend(exchange, confirmedRoutingKey, confirmedEvent);
            log.info("Published review.confirmed reviewId={} diagnosisId={}", review.getId(), review.getDiagnosisId());
        }

        if (review.getDecision() == ReviewDecision.CORRECTED) {
            ReviewEvent correctedEvent = buildEvent(review, "review.corrected", validatedDisease, correlationId);
            rabbitTemplate.convertAndSend(exchange, correctedRoutingKey, correctedEvent);
            log.info("Published review.corrected reviewId={} correctedLabel={}", review.getId(), validatedDisease);
        }

        if (review.getDecision() == ReviewDecision.REJECTED) {
            // RG03: Rejected diagnosis NEVER publishes review.confirmed and NEVER triggers a phytosanitary alert
            ReviewEvent rejectedEvent = buildEvent(review, "review.rejected", validatedDisease, correlationId);
            rabbitTemplate.convertAndSend(exchange, rejectedRoutingKey, rejectedEvent);
            log.info("Published review.rejected reviewId={} diagnosisId={}", review.getId(), review.getDiagnosisId());
        }
    }

    private ReviewEvent buildEvent(AgronomistReview review, String type, String validatedDisease, String correlationId) {
        return new ReviewEvent(
                UUID.randomUUID().toString(),
                correlationId,
                type,
                "1.0",
                Instant.now(),
                review.getId(),
                review.getDiagnosisId(),
                review.getImageId(),
                review.getParcelId(),
                review.getOwnerId(),
                review.getAgronomistId(),
                review.getDecision().name(),
                review.getOriginalPrediction(),
                validatedDisease,
                review.getCalibratedConfidence(),
                review.getSeverityLevel(),
                review.getAffectedAreaPct(),
                review.getModelVersion(),
                review.getComment()
        );
    }
}
