package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.DetectionDto;

import java.util.List;
import java.util.UUID;

public interface InferenceWorkerGateway {

    InferenceOutcome analyzeImage(UUID imageId, String objectKey, String organType, String correlationId);

    record InferenceOutcome(
            String status,
            String primaryDisease,
            double calibratedConfidence,
            boolean calibrated,
            List<DetectionDto> detections,
            String modelVersion,
            String abstentionReason,
            String errorMessage,
            long inferenceTimeMs
    ) {
    }
}
