package com.olive.platform.diagnosis.controller;

import com.olive.platform.diagnosis.dto.ServiceStatusResponse;
import com.olive.platform.diagnosis.security.AuthenticatedPrincipal;
import com.olive.platform.diagnosis.service.DiagnosisSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/disease-diagnoses")
@Tag(name = "Disease Diagnosis Service", description = "AI diagnosis orchestration, uncertainty management and history")
public class DiagnosisController {

    private final DiagnosisSummaryService summaryService;

    public DiagnosisController(DiagnosisSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for disease-diagnosis-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }
}
