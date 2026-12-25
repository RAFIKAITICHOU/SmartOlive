package com.olive.platform.diagnosis.entity;

import com.olive.platform.diagnosis.exception.InvalidDiagnosisStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "diagnoses")
public class Diagnosis {

    public static final String PROVISIONAL_WARNING_TEXT =
            "Résultat IA provisoire : ne remplace pas l'expertise d'un agronome et ne déclenche aucune alerte sans validation humaine.";

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    @Column(name = "parcel_id")
    private UUID parcelId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "object_key", length = 255)
    private String objectKey;

    @Column(name = "organ_type", length = 32)
    private String organType;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private DiagnosisStatus status;

    @Column(name = "primary_disease", length = 64)
    private String primaryDisease;

    @Column(name = "calibrated_confidence")
    private Double calibratedConfidence;

    @Column(name = "calibrated", nullable = false)
    private boolean calibrated;

    @Column(name = "detections_json", columnDefinition = "TEXT")
    private String detectionsJson;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "abstention_reason", length = 500)
    private String abstentionReason;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "inference_time_ms")
    private Long inferenceTimeMs;

    @Column(name = "provisional_warning", length = 500)
    private String provisionalWarning;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Diagnosis() {
    }

    public Diagnosis(
            UUID imageId,
            UUID parcelId,
            UUID ownerId,
            String objectKey,
            String organType,
            String idempotencyKey,
            String correlationId
    ) {
        this.id = UUID.randomUUID();
        this.imageId = imageId;
        this.parcelId = parcelId;
        this.ownerId = ownerId;
        this.objectKey = objectKey;
        this.organType = organType;
        this.idempotencyKey = idempotencyKey;
        this.status = DiagnosisStatus.PENDING;
        this.correlationId = correlationId;
        this.provisionalWarning = PROVISIONAL_WARNING_TEXT;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public boolean isTerminal() {
        return status == DiagnosisStatus.COMPLETED
                || status == DiagnosisStatus.ABSTAINED
                || status == DiagnosisStatus.CONFIRMED
                || status == DiagnosisStatus.INVALID_IMAGE;
    }

    public void markProcessing() {
        if (this.status != DiagnosisStatus.PENDING && this.status != DiagnosisStatus.FAILED) {
            throw new InvalidDiagnosisStateException(
                    "Cannot transition diagnosis from " + this.status + " to PROCESSING");
        }
        this.status = DiagnosisStatus.PROCESSING;
        this.errorMessage = null;
    }

    public void markCompleted(
            String primaryDisease,
            Double calibratedConfidence,
            boolean calibrated,
            String detectionsJson,
            String modelVersion,
            Long inferenceTimeMs
    ) {
        if (this.status != DiagnosisStatus.PROCESSING) {
            throw new InvalidDiagnosisStateException(
                    "Cannot transition diagnosis from " + this.status + " to COMPLETED");
        }
        this.status = DiagnosisStatus.COMPLETED;
        this.primaryDisease = primaryDisease;
        this.calibratedConfidence = calibratedConfidence;
        this.calibrated = calibrated;
        this.detectionsJson = detectionsJson;
        this.modelVersion = modelVersion;
        this.inferenceTimeMs = inferenceTimeMs;
        this.abstentionReason = null;
        this.errorMessage = null;
        this.provisionalWarning = PROVISIONAL_WARNING_TEXT;
    }

    public void markAbstained(
            String primaryDisease,
            Double calibratedConfidence,
            boolean calibrated,
            String detectionsJson,
            String modelVersion,
            String abstentionReason,
            Long inferenceTimeMs
    ) {
        if (this.status != DiagnosisStatus.PROCESSING) {
            throw new InvalidDiagnosisStateException(
                    "Cannot transition diagnosis from " + this.status + " to ABSTAINED");
        }
        this.status = DiagnosisStatus.ABSTAINED;
        this.primaryDisease = primaryDisease;
        this.calibratedConfidence = calibratedConfidence;
        this.calibrated = calibrated;
        this.detectionsJson = detectionsJson;
        this.modelVersion = modelVersion;
        this.abstentionReason = abstentionReason;
        this.inferenceTimeMs = inferenceTimeMs;
        this.errorMessage = null;
        this.provisionalWarning = PROVISIONAL_WARNING_TEXT;
    }

    public void markFailed(String errorMessage, String modelVersion) {
        if (this.status == DiagnosisStatus.CONFIRMED) {
            throw new InvalidDiagnosisStateException(
                    "Cannot transition already CONFIRMED diagnosis to FAILED");
        }
        this.status = DiagnosisStatus.FAILED;
        this.errorMessage = errorMessage != null && errorMessage.length() > 500
                ? errorMessage.substring(0, 500)
                : errorMessage;
        if (modelVersion != null && !modelVersion.isBlank()) {
            this.modelVersion = modelVersion;
        }
    }

    public void markConfirmed(String validatedDisease) {
        if (this.status != DiagnosisStatus.COMPLETED && this.status != DiagnosisStatus.ABSTAINED) {
            throw new InvalidDiagnosisStateException(
                    "Cannot confirm diagnosis from state " + this.status
                            + " (must be COMPLETED or ABSTAINED)");
        }
        this.status = DiagnosisStatus.CONFIRMED;
        if (validatedDisease != null && !validatedDisease.isBlank()) {
            this.primaryDisease = validatedDisease;
        }
        this.provisionalWarning = "Diagnostic confirmé par un agronome.";
    }

    public UUID getId() { return id; }
    public UUID getImageId() { return imageId; }
    public UUID getParcelId() { return parcelId; }
    public UUID getOwnerId() { return ownerId; }
    public String getObjectKey() { return objectKey; }
    public String getOrganType() { return organType; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public DiagnosisStatus getStatus() { return status; }
    public String getPrimaryDisease() { return primaryDisease; }
    public Double getCalibratedConfidence() { return calibratedConfidence; }
    public boolean isCalibrated() { return calibrated; }
    public String getDetectionsJson() { return detectionsJson; }
    public String getModelVersion() { return modelVersion; }
    public String getCorrelationId() { return correlationId; }
    public String getAbstentionReason() { return abstentionReason; }
    public String getErrorMessage() { return errorMessage; }
    public Long getInferenceTimeMs() { return inferenceTimeMs; }
    public String getProvisionalWarning() { return provisionalWarning; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
