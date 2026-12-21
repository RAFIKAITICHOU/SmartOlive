package com.olive.platform.image.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateParcelRequest(
        @NotBlank(message = "Parcel name is required")
        @Size(min = 2, max = 120, message = "Parcel name must be between 2 and 120 characters")
        String name,

        @Size(max = 100, message = "Region must be at most 100 characters")
        String region,

        @Size(max = 100, message = "Olive variety must be at most 100 characters")
        String oliveVariety,

        @Positive(message = "Area in hectares must be positive")
        Double areaHectares
) {
}
