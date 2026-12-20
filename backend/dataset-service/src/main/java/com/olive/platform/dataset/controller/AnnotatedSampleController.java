package com.olive.platform.dataset.controller;

import com.olive.platform.dataset.dto.ServiceStatusResponse;
import com.olive.platform.dataset.security.AuthenticatedPrincipal;
import com.olive.platform.dataset.service.AnnotatedSampleSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dataset")
@Tag(name = "Dataset Service", description = "Curated storage of agronomist-corrected annotations for future retraining")
public class AnnotatedSampleController {

    private final AnnotatedSampleSummaryService summaryService;

    public AnnotatedSampleController(AnnotatedSampleSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for dataset-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }
}
