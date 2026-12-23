package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.DiagnosisRequestedEvent;
import com.olive.platform.diagnosis.dto.ImageUploadedEvent;
import com.olive.platform.diagnosis.dto.ReviewConfirmedEvent;
import com.olive.platform.diagnosis.entity.Diagnosis;
import com.olive.platform.diagnosis.entity.KnownImage;
import com.olive.platform.diagnosis.entity.ProcessedEvent;
import com.olive.platform.diagnosis.mapper.DiagnosisMapper;
import com.olive.platform.diagnosis.repository.DiagnosisRepository;
import com.olive.platform.diagnosis.repository.KnownImageRepository;
import com.olive.platform.diagnosis.repository.ProcessedEventRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
public class DiagnosisOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(DiagnosisOrchestratorService.class);

    private final DiagnosisRepository diagnosisRepository;
    private final KnownImageRepository knownImageRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final InferenceWorkerGateway inferenceWorkerGateway;
    private final DiagnosisEventPublisher eventPublisher;
    private final DiagnosisMapper diagnosisMapper;
    private final double abstentionThreshold;
    private final MeterRegistry meterRegistry;

    public DiagnosisOrchestratorService(
            DiagnosisRepository diagnosisRepository,
            KnownImageRepository knownImageRepository,
            ProcessedEventRepository processedEventRepository,
            InferenceWorkerGateway inferenceWorkerGateway,
            DiagnosisEventPublisher eventPublisher,
            DiagnosisMapper diagnosisMapper,
            double abstentionThreshold
    ) {
        this(diagnosisRepository, knownImageRepository, processedEventRepository,
                inferenceWorkerGateway, eventPublisher, diagnosisMapper, abstentionThreshold, null);
    }

    @Autowired
    public DiagnosisOrchestratorService(
            DiagnosisRepository diagnosisRepository,
            KnownImageRepository knownImageRepository,
            ProcessedEventRepository processedEventRepository,
            InferenceWorkerGateway inferenceWorkerGateway,
            DiagnosisEventPublisher eventPublisher,
            DiagnosisMapper diagnosisMapper,
            @Value("${app.diagnosis.abstention-threshold:0.45}") double abstentionThreshold,
            MeterRegistry meterRegistry
    ) {
        this.diagnosisRepository = diagnosisRepository;
        this.knownImageRepository = knownImageRepository;
        this.processedEventRepository = processedEventRepository;
        this.inferenceWorkerGateway = inferenceWorkerGateway;
        this.eventPublisher = eventPublisher;
        this.diagnosisMapper = diagnosisMapper;
        this.abstentionThreshold = abstentionThreshold;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public void handleImageUploaded(ImageUploadedEvent event) {
        if (event == null || event.eventId() == null) {
            return;
        }
        if (processedEventRepository.existsById(event.eventId())) {
            log.debug("Ignoring duplicate image.uploaded eventId={}", event.eventId());
            return;
        }
        if (!"VALID".equalsIgnoreCase(event.qualityStatus())) {
            log.warn("Ignoring non-VALID image.uploaded event imageId={} status={}",
                    event.imageId(), event.qualityStatus());
            processedEventRepository.save(new ProcessedEvent(event.eventId(), "image.uploaded"));
            return;
        }

        if (!knownImageRepository.existsById(event.imageId())) {
            KnownImage knownImage = new KnownImage(
                    event.imageId(),
                    event.parcelId(),
                    event.ownerId(),
                    event.objectKey(),
                    event.organType(),
                    event.qualityStatus(),
                    event.qualityScore()
            );
            knownImageRepository.save(knownImage);
        }
        processedEventRepository.save(new ProcessedEvent(event.eventId(), "image.uploaded"));
        log.info("Registered validated imageId={} for diagnosis orchestration", event.imageId());
    }

    @Transactional
    public void processDiagnosisRequest(DiagnosisRequestedEvent event) {
        if (event == null || event.eventId() == null) {
            return;
        }
        if (processedEventRepository.existsById(event.eventId())) {
            log.debug("Ignoring duplicate diagnosis.requested eventId={}", event.eventId());
            return;
        }

        Optional<Diagnosis> optional = diagnosisRepository.findById(event.diagnosisId());
        if (optional.isEmpty()) {
            log.warn("Diagnosis record not found for diagnosisId={}", event.diagnosisId());
            return;
        }

        Diagnosis diagnosis = optional.get();
        if (diagnosis.isTerminal()) {
            log.info("Skipping already terminal diagnosisId={} status={}", diagnosis.getId(), diagnosis.getStatus());
            processedEventRepository.save(new ProcessedEvent(event.eventId(), "diagnosis.requested"));
            return;
        }

        diagnosis.markProcessing();
        diagnosisRepository.save(diagnosis);

        try {
            InferenceWorkerGateway.InferenceOutcome outcome = inferenceWorkerGateway.analyzeImage(
                    diagnosis.getImageId(),
                    diagnosis.getObjectKey(),
                    diagnosis.getOrganType(),
                    diagnosis.getCorrelationId()
            );

            String detectionsJson = diagnosisMapper.serializeDetections(outcome.detections());

            if ("FAILED".equalsIgnoreCase(outcome.status())) {
                diagnosis.markFailed(
                        outcome.errorMessage() != null ? outcome.errorMessage() : "Inference worker returned FAILED",
                        outcome.modelVersion()
                );
                diagnosisRepository.save(diagnosis);
                processedEventRepository.save(new ProcessedEvent(event.eventId(), "diagnosis.requested"));
                recordMetrics("FAILED", outcome.inferenceTimeMs());
                eventPublisher.publishDiagnosisFailed(diagnosis);
                return;
            }

            boolean shouldAbstain = "ABSTAINED".equalsIgnoreCase(outcome.status())
                    || outcome.detections() == null
                    || outcome.detections().isEmpty()
                    || outcome.calibratedConfidence() < abstentionThreshold;

            if (shouldAbstain) {
                String reason = (outcome.abstentionReason() != null && !outcome.abstentionReason().isBlank())
                        ? outcome.abstentionReason()
                        : String.format(
                                Locale.ROOT,
                                "Confidence %.2f below abstention threshold %.2f; agronomist review required",
                                outcome.calibratedConfidence(),
                                abstentionThreshold
                        );
                diagnosis.markAbstained(
                        outcome.primaryDisease(),
                        outcome.calibratedConfidence(),
                        outcome.calibrated(),
                        detectionsJson,
                        outcome.modelVersion(),
                        reason,
                        outcome.inferenceTimeMs()
                );
            } else {
                diagnosis.markCompleted(
                        outcome.primaryDisease(),
                        outcome.calibratedConfidence(),
                        outcome.calibrated(),
                        detectionsJson,
                        outcome.modelVersion(),
                        outcome.inferenceTimeMs()
                );
            }

            diagnosisRepository.save(diagnosis);
            processedEventRepository.save(new ProcessedEvent(event.eventId(), "diagnosis.requested"));
            recordMetrics(diagnosis.getStatus().name(), outcome.inferenceTimeMs());
            eventPublisher.publishDiagnosisCompleted(diagnosis);
        } catch (Exception ex) {
            log.error("Unexpected error while processing diagnosisId={}: {}", diagnosis.getId(), ex.getMessage());
            diagnosis.markFailed("Diagnosis orchestration error: " + ex.getMessage(), null);
            diagnosisRepository.save(diagnosis);
            processedEventRepository.save(new ProcessedEvent(event.eventId(), "diagnosis.requested"));
            recordMetrics("FAILED", 0L);
            eventPublisher.publishDiagnosisFailed(diagnosis);
        }
    }

    private void recordMetrics(String status, long inferenceTimeMs) {
        if (meterRegistry == null) {
            return;
        }
        meterRegistry.counter("olive_diagnoses_total", "status", status).increment();
        if (inferenceTimeMs > 0) {
            meterRegistry.timer("olive_diagnosis_inference_duration")
                    .record(inferenceTimeMs, TimeUnit.MILLISECONDS);
        }
    }

    @Transactional
    public void handleReviewConfirmed(ReviewConfirmedEvent event) {
        if (event == null || event.eventId() == null || processedEventRepository.existsById(event.eventId())) {
            return;
        }
        diagnosisRepository.findById(event.diagnosisId()).ifPresent(diagnosis -> {
            diagnosis.markConfirmed(event.validatedDisease());
            diagnosisRepository.save(diagnosis);
            log.info("Updated diagnosisId={} to CONFIRMED (disease={})", diagnosis.getId(), diagnosis.getPrimaryDisease());
        });
        processedEventRepository.save(new ProcessedEvent(event.eventId(), "review.confirmed"));
    }
}
