package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.CreateDiagnosisRequest;
import com.olive.platform.diagnosis.dto.DiagnosisResponse;
import com.olive.platform.diagnosis.entity.Diagnosis;
import com.olive.platform.diagnosis.entity.DiagnosisStatus;
import com.olive.platform.diagnosis.entity.KnownImage;
import com.olive.platform.diagnosis.exception.ForbiddenResourceException;
import com.olive.platform.diagnosis.exception.InvalidImageForDiagnosisException;
import com.olive.platform.diagnosis.exception.ResourceNotFoundException;
import com.olive.platform.diagnosis.mapper.DiagnosisMapper;
import com.olive.platform.diagnosis.repository.DiagnosisRepository;
import com.olive.platform.diagnosis.repository.KnownImageRepository;
import com.olive.platform.diagnosis.security.AuthenticatedPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DiagnosisService {

    private static final List<DiagnosisStatus> ACTIVE_STATUSES =
            List.of(DiagnosisStatus.PENDING, DiagnosisStatus.PROCESSING);

    private final DiagnosisRepository diagnosisRepository;
    private final KnownImageRepository knownImageRepository;
    private final DiagnosisEventPublisher eventPublisher;
    private final DiagnosisMapper diagnosisMapper;

    public DiagnosisService(
            DiagnosisRepository diagnosisRepository,
            KnownImageRepository knownImageRepository,
            DiagnosisEventPublisher eventPublisher,
            DiagnosisMapper diagnosisMapper
    ) {
        this.diagnosisRepository = diagnosisRepository;
        this.knownImageRepository = knownImageRepository;
        this.eventPublisher = eventPublisher;
        this.diagnosisMapper = diagnosisMapper;
    }

    @Transactional
    public DiagnosisResponse requestDiagnosis(
            CreateDiagnosisRequest request,
            AuthenticatedPrincipal principal,
            String idempotencyKey,
            String correlationId
    ) {
        String normalizedKey = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : null;
        if (normalizedKey != null) {
            Optional<Diagnosis> existingByKey =
                    diagnosisRepository.findByOwnerIdAndIdempotencyKey(principal.userId(), normalizedKey);
            if (existingByKey.isPresent()) {
                return diagnosisMapper.toResponse(existingByKey.get());
            }
        }

        KnownImage image = knownImageRepository.findById(request.imageId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Validated plant image not found: " + request.imageId()));

        if (!"ROLE_ADMIN".equals(principal.role()) && !image.getOwnerId().equals(principal.userId())) {
            throw new ForbiddenResourceException("You cannot request a diagnosis for another user's image");
        }

        // RG01: An invalid or unusable image must never be sent to AI inference
        if (!"VALID".equalsIgnoreCase(image.getQualityStatus())) {
            throw new InvalidImageForDiagnosisException(
                    "Image is not valid for AI diagnosis (qualityStatus=" + image.getQualityStatus() + ")");
        }

        // EF06: Prevent duplicate in-flight diagnosis requests for the same image
        Optional<Diagnosis> existingActive = diagnosisRepository
                .findFirstByImageIdAndStatusInOrderByCreatedAtDesc(image.getImageId(), ACTIVE_STATUSES);
        if (existingActive.isPresent()) {
            return diagnosisMapper.toResponse(existingActive.get());
        }

        String resolvedCorrelation = (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : UUID.randomUUID().toString();

        Diagnosis diagnosis = new Diagnosis(
                image.getImageId(),
                image.getParcelId(),
                image.getOwnerId(),
                image.getObjectKey(),
                image.getOrganType(),
                normalizedKey,
                resolvedCorrelation
        );
        Diagnosis saved = diagnosisRepository.save(diagnosis);
        eventPublisher.publishDiagnosisRequested(saved);

        return diagnosisMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public DiagnosisResponse getDiagnosis(UUID diagnosisId, AuthenticatedPrincipal principal) {
        Diagnosis diagnosis = diagnosisRepository.findById(diagnosisId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnosis not found: " + diagnosisId));
        if (!isPrivileged(principal) && !diagnosis.getOwnerId().equals(principal.userId())) {
            throw new ForbiddenResourceException("You do not have access to this diagnosis");
        }
        return diagnosisMapper.toResponse(diagnosis);
    }

    @Transactional(readOnly = true)
    public List<DiagnosisResponse> listDiagnoses(AuthenticatedPrincipal principal) {
        List<Diagnosis> items = isPrivileged(principal)
                ? diagnosisRepository.findAll()
                : diagnosisRepository.findByOwnerIdOrderByCreatedAtDesc(principal.userId());
        return items.stream().map(diagnosisMapper::toResponse).toList();
    }

    private boolean isPrivileged(AuthenticatedPrincipal principal) {
        return "ROLE_ADMIN".equals(principal.role()) || "ROLE_AGRONOMIST".equals(principal.role());
    }
}
