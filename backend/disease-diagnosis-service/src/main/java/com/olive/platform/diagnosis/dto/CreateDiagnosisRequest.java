package com.olive.platform.diagnosis.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateDiagnosisRequest(
        @NotNull(message = "imageId is required")
        UUID imageId
) {
}
