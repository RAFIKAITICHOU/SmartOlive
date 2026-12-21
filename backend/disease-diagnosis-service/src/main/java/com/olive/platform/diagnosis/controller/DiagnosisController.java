package com.olive.platform.diagnosis.controller;

import com.olive.platform.diagnosis.dto.CreateDiagnosisRequest;
import com.olive.platform.diagnosis.dto.DiagnosisResponse;
import com.olive.platform.diagnosis.dto.ServiceStatusResponse;
import com.olive.platform.diagnosis.security.AuthenticatedPrincipal;
import com.olive.platform.diagnosis.service.DiagnosisService;
import com.olive.platform.diagnosis.service.DiagnosisSummaryService;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/disease-diagnoses")
@Tag(name = "Disease Diagnosis Service", description = "Asynchronous AI diagnosis orchestration, uncertainty management and history (EF06-EF10)")
public class DiagnosisController {

    private final DiagnosisSummaryService summaryService;
    private final DiagnosisService diagnosisService;

    public DiagnosisController(
            DiagnosisSummaryService summaryService,
            DiagnosisService diagnosisService
    ) {
        this.summaryService = summaryService;
        this.diagnosisService = diagnosisService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for disease-diagnosis-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('FARMER', 'ADMIN')")
    @RateLimiter(name = "diagnosisApi")
    @Operation(summary = "Request an asynchronous AI diagnosis for a validated image (202 Accepted)")
    public ResponseEntity<DiagnosisResponse> createDiagnosis(
            @Valid @RequestBody CreateDiagnosisRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        DiagnosisResponse response = diagnosisService.requestDiagnosis(
                request,
                principal,
                idempotencyKey,
                correlationId
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "List diagnoses accessible to the caller")
    public ResponseEntity<List<DiagnosisResponse>> listDiagnoses(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(diagnosisService.listDiagnoses(principal));
    }

    @GetMapping("/{diagnosisId}")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Retrieve diagnosis status, predictions, calibrated confidence and model version")
    public ResponseEntity<DiagnosisResponse> getDiagnosis(
            @PathVariable UUID diagnosisId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(diagnosisService.getDiagnosis(diagnosisId, principal));
    }
}
