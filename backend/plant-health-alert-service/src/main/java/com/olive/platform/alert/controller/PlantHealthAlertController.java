package com.olive.platform.alert.controller;

import com.olive.platform.alert.dto.AlertResponse;
import com.olive.platform.alert.dto.ServiceStatusResponse;
import com.olive.platform.alert.security.AuthenticatedPrincipal;
import com.olive.platform.alert.service.PlantHealthAlertService;
import com.olive.platform.alert.service.PlantHealthAlertSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/alerts")
@Tag(name = "Plant Health Alert Service", description = "Phytosanitary alerts created exclusively after human agronomist confirmation (EF14 / RG03)")
public class PlantHealthAlertController {

    private final PlantHealthAlertSummaryService summaryService;
    private final PlantHealthAlertService alertService;

    public PlantHealthAlertController(
            PlantHealthAlertSummaryService summaryService,
            PlantHealthAlertService alertService
    ) {
        this.summaryService = summaryService;
        this.alertService = alertService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for plant-health-alert-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "List confirmed phytosanitary alerts accessible to the caller")
    public ResponseEntity<List<AlertResponse>> listAlerts(
            @RequestParam(value = "parcelId", required = false) UUID parcelId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(alertService.listAlerts(principal, parcelId));
    }

    @GetMapping("/{alertId}")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Retrieve alert details by ID")
    public ResponseEntity<AlertResponse> getAlert(
            @PathVariable UUID alertId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(alertService.getAlert(alertId, principal));
    }

    @PatchMapping("/{alertId}/acknowledge")
    @PreAuthorize("hasAnyRole('FARMER', 'ADMIN')")
    @Operation(summary = "Mark a phytosanitary alert as acknowledged")
    public ResponseEntity<AlertResponse> acknowledgeAlert(
            @PathVariable UUID alertId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(alertService.acknowledgeAlert(alertId, principal));
    }
}
