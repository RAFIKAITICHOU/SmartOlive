package com.olive.platform.review.controller;

import com.olive.platform.review.dto.ServiceStatusResponse;
import com.olive.platform.review.security.AuthenticatedPrincipal;
import com.olive.platform.review.service.AgronomistReviewSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agronomist-reviews")
@Tag(name = "Agronomist Review Service", description = "Human expert validation, confirmation and correction of AI diagnoses")
public class AgronomistReviewController {

    private final AgronomistReviewSummaryService summaryService;

    public AgronomistReviewController(AgronomistReviewSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Verify authenticated access and persistence status for agronomist-review-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }
}
