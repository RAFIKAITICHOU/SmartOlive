package com.olive.platform.image.service;

import com.olive.platform.image.dto.ImageQualityReport;
import com.olive.platform.image.dto.PlantImageResponse;
import com.olive.platform.image.entity.ImageQualityStatus;
import com.olive.platform.image.entity.OrganType;
import com.olive.platform.image.entity.Parcel;
import com.olive.platform.image.entity.PlantImage;
import com.olive.platform.image.exception.ForbiddenResourceException;
import com.olive.platform.image.exception.ResourceNotFoundException;
import com.olive.platform.image.mapper.PlantImageMapper;
import com.olive.platform.image.repository.PlantImageRepository;
import com.olive.platform.image.security.AuthenticatedPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PlantImageService {

    private final PlantImageRepository plantImageRepository;
    private final ParcelService parcelService;
    private final ImageQualityService imageQualityService;
    private final ObjectStorageService objectStorageService;
    private final PlantImageEventPublisher eventPublisher;
    private final PlantImageMapper plantImageMapper;

    public PlantImageService(
            PlantImageRepository plantImageRepository,
            ParcelService parcelService,
            ImageQualityService imageQualityService,
            ObjectStorageService objectStorageService,
            PlantImageEventPublisher eventPublisher,
            PlantImageMapper plantImageMapper
    ) {
        this.plantImageRepository = plantImageRepository;
        this.parcelService = parcelService;
        this.imageQualityService = imageQualityService;
        this.objectStorageService = objectStorageService;
        this.eventPublisher = eventPublisher;
        this.plantImageMapper = plantImageMapper;
    }

    @Transactional
    public PlantImageResponse uploadImage(
            UUID parcelId,
            OrganType organType,
            byte[] fileBytes,
            Instant capturedAt,
            AuthenticatedPrincipal principal,
            String correlationId
    ) {
        Parcel parcel = parcelService.getAuthorizedParcelEntity(parcelId, principal);
        if (!parcel.getOwnerId().equals(principal.userId()) && !"ROLE_ADMIN".equals(principal.role())) {
            throw new ForbiddenResourceException("Only the parcel owner can upload images to this parcel");
        }

        ImageQualityReport report = imageQualityService.inspect(fileBytes);
        UUID imageId = UUID.randomUUID();
        String extension = "image/png".equals(report.detectedMimeType()) ? "png" : "jpg";
        String objectKey = report.isValid()
                ? "parcels/%s/%s.%s".formatted(parcel.getId(), imageId, extension)
                : "rejected/%s/%s".formatted(parcel.getId(), imageId);

        byte[] storedBytes = fileBytes;
        if (report.isValid()) {
            // Strip EXIF/GPS/XMP metadata and re-encode cleanly before storing in private MinIO bucket
            storedBytes = imageQualityService.stripMetadataAndSanitize(fileBytes, report.detectedMimeType());
            objectStorageService.upload(objectKey, storedBytes, report.detectedMimeType());
        }

        PlantImage entity = new PlantImage(
                imageId,
                parcel.getId(),
                parcel.getOwnerId(),
                organType,
                objectKey,
                report.detectedMimeType(),
                storedBytes != null ? storedBytes.length : 0L,
                report.width(),
                report.height(),
                report.blurScore(),
                report.brightnessScore(),
                report.antivirusStatus(),
                report.status(),
                report.qualityScore(),
                report.rejectionReason(),
                capturedAt != null ? capturedAt : Instant.now()
        );
        PlantImage saved = plantImageRepository.save(entity);

        // RG01: Never publish image.uploaded or trigger inference for invalid/unusable images
        if (saved.getQualityStatus() == ImageQualityStatus.VALID) {
            eventPublisher.publishImageUploaded(saved, correlationId);
        }

        return plantImageMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PlantImageResponse> listImages(AuthenticatedPrincipal principal) {
        List<PlantImage> images = isPrivileged(principal)
                ? plantImageRepository.findAll()
                : plantImageRepository.findByOwnerIdOrderByCapturedAtDesc(principal.userId());
        return images.stream().map(plantImageMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PlantImageResponse getImage(UUID imageId, AuthenticatedPrincipal principal) {
        return plantImageMapper.toResponse(getAuthorizedImage(imageId, principal));
    }

    @Transactional(readOnly = true)
    public ImageBinaryPayload downloadImageContent(UUID imageId, AuthenticatedPrincipal principal) {
        PlantImage image = getAuthorizedImage(imageId, principal);
        if (image.getQualityStatus() != ImageQualityStatus.VALID) {
            throw new IllegalArgumentException("Rejected image has no stored binary content");
        }
        byte[] bytes = objectStorageService.download(image.getObjectKey());
        return new ImageBinaryPayload(bytes, image.getMimeType());
    }

    private PlantImage getAuthorizedImage(UUID imageId, AuthenticatedPrincipal principal) {
        PlantImage image = plantImageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Plant image not found: " + imageId));
        if (!isPrivileged(principal) && !image.getOwnerId().equals(principal.userId())) {
            throw new ForbiddenResourceException("You do not have access to this plant image");
        }
        return image;
    }

    private boolean isPrivileged(AuthenticatedPrincipal principal) {
        return "ROLE_ADMIN".equals(principal.role()) || "ROLE_AGRONOMIST".equals(principal.role());
    }

    public record ImageBinaryPayload(byte[] bytes, String mimeType) {
    }
}
