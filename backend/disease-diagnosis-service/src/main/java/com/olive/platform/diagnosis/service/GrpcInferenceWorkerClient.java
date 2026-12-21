package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.DetectionDto;
import com.olive.platform.diagnosis.grpc.v1.DiagnosisResponse;
import com.olive.platform.diagnosis.grpc.v1.DiseaseInferenceGrpc;
import com.olive.platform.diagnosis.grpc.v1.ImageRequest;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class GrpcInferenceWorkerClient implements InferenceWorkerGateway {

    private static final Logger log = LoggerFactory.getLogger(GrpcInferenceWorkerClient.class);

    private final DiseaseInferenceGrpc.DiseaseInferenceBlockingStub blockingStub;
    private final long deadlineMs;

    public GrpcInferenceWorkerClient(
            DiseaseInferenceGrpc.DiseaseInferenceBlockingStub blockingStub,
            @Value("${app.grpc.deadline-ms:15000}") long deadlineMs
    ) {
        this.blockingStub = blockingStub;
        this.deadlineMs = deadlineMs;
    }

    @Override
    @CircuitBreaker(name = "aiWorkerGrpc", fallbackMethod = "analyzeImageFallback")
    @Retry(name = "aiWorkerGrpc")
    public InferenceOutcome analyzeImage(UUID imageId, String objectKey, String organType, String correlationId) {
        ImageRequest request = ImageRequest.newBuilder()
                .setImageId(imageId.toString())
                .setObjectKey(objectKey)
                .setOrganType(organType != null ? organType : "LEAF")
                .setCorrelationId(correlationId != null ? correlationId : "")
                .build();

        DiagnosisResponse response = blockingStub
                .withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                .analyzeImage(request);

        List<DetectionDto> detections = response.getDetectionsList().stream()
                .map(det -> new DetectionDto(
                        det.getDisease(),
                        det.getConfidence(),
                        det.getCalibratedConfidence(),
                        det.getBoundingBoxList().stream().map(Float::doubleValue).toList()
                ))
                .toList();

        return new InferenceOutcome(
                response.getStatus(),
                response.getPrimaryDisease(),
                response.getCalibratedConfidence(),
                response.getCalibrated(),
                detections,
                response.getModelVersion(),
                response.getAbstentionReason(),
                response.getErrorMessage(),
                response.getInferenceTimeMs()
        );
    }

    @SuppressWarnings("unused")
    private InferenceOutcome analyzeImageFallback(
            UUID imageId,
            String objectKey,
            String organType,
            String correlationId,
            Throwable cause
    ) {
        log.error("AI inference worker unavailable (fallback triggered) imageId={} correlationId={}: {}",
                imageId, correlationId, cause.getMessage());
        return new InferenceOutcome(
                "FAILED",
                null,
                0.0,
                false,
                Collections.emptyList(),
                null,
                null,
                "AI inference worker temporarily unavailable: " + cause.getMessage(),
                0L
        );
    }
}
