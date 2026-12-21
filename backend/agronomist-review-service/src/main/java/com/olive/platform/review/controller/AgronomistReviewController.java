package com.olive.platform.review.controller;

import com.olive.platform.review.dto.ReviewDecisionRequest;
import com.olive.platform.review.dto.ReviewQueueItemResponse;
import com.olive.platform.review.dto.ReviewResponse;
import com.olive.platform.review.dto.ServiceStatusResponse;
import com.olive.platform.review.security.AuthenticatedPrincipal;
import com.olive.platform.review.service.AgronomistReviewService;
import com.olive.platform.review.service.AgronomistReviewSummaryService;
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
@RequestMapping("/api/agronomist-reviews")
@PreAuthorize("hasAnyRole('AGRONOMIST', 'ADMIN')")
@Tag(name = "Agronomist Review Service", description = "Human expert validation queue, confirmation, correction and audit history (EF11-EF12)")
public class AgronomistReviewController {

    private final AgronomistReviewSummaryService summaryService;
    private final AgronomistReviewService reviewService;

    public AgronomistReviewController(
            AgronomistReviewSummaryService summaryService,
            AgronomistReviewService reviewService
    ) {
        this.summaryService = summaryService;
        this.reviewService = reviewService;
    }

    @GetMapping("/status")
    @Operation(summary = "Verify authenticated access and persistence status for agronomist-review-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }

    @GetMapping("/queue")
    @Operation(summary = "List diagnoses awaiting agronomist validation (uncertain/ABSTAINED prioritized)")
    public ResponseEntity<List<ReviewQueueItemResponse>> listPendingQueue() {
        return ResponseEntity.ok(reviewService.listPendingQueue());
    }

    @GetMapping
    @Operation(summary = "List all historical agronomist review decisions")
    public ResponseEntity<List<ReviewResponse>> listReviews() {
        return ResponseEntity.ok(reviewService.listAllReviews());
    }

    @GetMapping("/{diagnosisId}")
    @Operation(summary = "Retrieve an agronomist review by diagnosisId")
    public ResponseEntity<ReviewResponse> getReview(@PathVariable UUID diagnosisId) {
        return ResponseEntity.ok(reviewService.getReviewByDiagnosisId(diagnosisId));
    }

    @PostMapping("/{diagnosisId}/decision")
    @Operation(summary = "Submit an agronomist validation decision (CONFIRMED, CORRECTED or REJECTED)")
    public ResponseEntity<ReviewResponse> submitDecision(
            @PathVariable UUID diagnosisId,
            @Valid @RequestBody ReviewDecisionRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.submitDecision(diagnosisId, request, principal, correlationId));
    }
}
