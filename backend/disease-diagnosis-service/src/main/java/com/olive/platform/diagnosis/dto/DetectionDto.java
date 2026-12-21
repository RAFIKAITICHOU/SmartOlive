package com.olive.platform.diagnosis.dto;

import java.util.List;

public record DetectionDto(
        String disease,
        double confidence,
        double calibratedConfidence,
        List<Double> boundingBox
) {
}
