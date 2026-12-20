package com.olive.platform.alert.controller;

import com.olive.platform.alert.dto.ServiceStatusResponse;
import com.olive.platform.alert.security.AuthenticatedPrincipal;
import com.olive.platform.alert.service.PlantHealthAlertSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
@Tag(name = "Plant Health Alert Service", description = "Phytosanitary alert generation exclusively after human validation")
public class PlantHealthAlertController {

    private final PlantHealthAlertSummaryService summaryService;

    public PlantHealthAlertController(PlantHealthAlertSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for plant-health-alert-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }
}
