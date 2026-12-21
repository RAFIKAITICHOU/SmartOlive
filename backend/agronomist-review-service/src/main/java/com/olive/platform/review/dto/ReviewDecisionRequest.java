package com.olive.platform.review.dto;

import com.olive.platform.review.entity.ReviewDecision;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewDecisionRequest(
        @NotNull(message = "Decision is required (CONFIRMED, CORRECTED, REJECTED)")
        ReviewDecision decision,

        @Size(max = 64, message = "Corrected disease must be at most 64 characters")
        String correctedDisease,

        @Size(max = 32, message = "Severity level must be LOW, MEDIUM, HIGH or CRITICAL")
        String severityLevel,

        @DecimalMin(value = "0.0", message = "Affected area percentage must be >= 0")
        @DecimalMax(value = "100.0", message = "Affected area percentage must be <= 100")
        Double affectedAreaPct,

        @Size(max = 1000, message = "Comment must be at most 1000 characters")
        String comment
) {
}
