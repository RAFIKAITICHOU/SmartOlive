package com.olive.platform.image.controller;

import com.olive.platform.image.dto.PlantImageResponse;
import com.olive.platform.image.dto.ServiceStatusResponse;
import com.olive.platform.image.entity.OrganType;
import com.olive.platform.image.security.AuthenticatedPrincipal;
import com.olive.platform.image.service.PlantImageService;
import com.olive.platform.image.service.PlantImageSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.PastOrPresent;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/plant-images")
@Tag(name = "Plant Image Service", description = "Image upload, quality control, antivirus scan and private MinIO storage (EF03-EF05)")
public class PlantImageController {

    private final PlantImageSummaryService summaryService;
    private final PlantImageService plantImageService;

    public PlantImageController(
            PlantImageSummaryService summaryService,
            PlantImageService plantImageService
    ) {
        this.summaryService = summaryService;
        this.plantImageService = plantImageService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for plant-image-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('FARMER', 'ADMIN')")
    @Operation(summary = "Upload an olive photo with quality inspection, antivirus scan and MinIO storage")
    public ResponseEntity<PlantImageResponse> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam("parcelId") UUID parcelId,
            @RequestParam(value = "organType", defaultValue = "LEAF") OrganType organType,
            @RequestParam(value = "capturedAt", required = false) @PastOrPresent(message = "capturedAt cannot be in the future") Instant capturedAt,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) throws IOException {
        PlantImageResponse response = plantImageService.uploadImage(
                parcelId,
                organType,
                file.getBytes(),
                capturedAt,
                principal,
                correlationId
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "List uploaded plant images accessible to the caller")
    public ResponseEntity<List<PlantImageResponse>> listImages(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(plantImageService.listImages(principal));
    }

    @GetMapping("/{imageId}")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Retrieve metadata and quality report for a plant image")
    public ResponseEntity<PlantImageResponse> getImage(
            @PathVariable UUID imageId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(plantImageService.getImage(imageId, principal));
    }

    @GetMapping("/{imageId}/content")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Download private image binary from MinIO (authorized owner or agronomist only)")
    public ResponseEntity<byte[]> downloadImageContent(
            @PathVariable UUID imageId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        PlantImageService.ImageBinaryPayload payload = plantImageService.downloadImageContent(imageId, principal);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.mimeType()))
                .body(payload.bytes());
    }
}
