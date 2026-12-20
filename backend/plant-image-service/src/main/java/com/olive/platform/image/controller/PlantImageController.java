package com.olive.platform.image.controller;

import com.olive.platform.image.dto.ServiceStatusResponse;
import com.olive.platform.image.security.AuthenticatedPrincipal;
import com.olive.platform.image.service.PlantImageSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plant-images")
@Tag(name = "Plant Image Service", description = "Parcel management, image upload, quality control and MinIO storage")
public class PlantImageController {

    private final PlantImageSummaryService summaryService;

    public PlantImageController(PlantImageSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for plant-image-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }
}
