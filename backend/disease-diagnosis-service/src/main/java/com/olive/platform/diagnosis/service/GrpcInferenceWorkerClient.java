package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.DetectionDto;
import com.olive.platform.diagnosis.grpc.v1.DiagnosisResponse;
import com.olive.platform.diagnosis.grpc.v1.DiseaseInferenceGrpc;
import com.olive.platform.diagnosis.grpc.v1.ImageRequest;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class GrpcInferenceWorkerClient implements InferenceWorkerGateway {

    private static final Logger log = LoggerFactory.getLogger(GrpcInferenceWorkerClient.class);

    private static final Metadata.Key<String> SERVICE_TOKEN_HEADER =
            Metadata.Key.of("x-service-token", Metadata.ASCII_STRING_MARSHALLER);

    private static final Set<String> ALLOWED_DISEASE_CLASSES = Set.of(
            "peacock_spot",
            "aculus",
            "tuberculosis",
            "psyllid",
            "black_scale",
            "anthracnose",
            "olive_fly",
            "healthy"
    );

    private static final Set<String> ALLOWED_STATUSES = Set.of("COMPLETED", "ABSTAINED", "FAILED");

    private final DiseaseInferenceGrpc.DiseaseInferenceBlockingStub blockingStub;
    private final long deadlineMs;
    private final String serviceToken;

    public GrpcInferenceWorkerClient(
            DiseaseInferenceGrpc.DiseaseInferenceBlockingStub blockingStub,
            long deadlineMs
    ) {
        this(blockingStub, deadlineMs, "");
    }

    @Autowired
    public GrpcInferenceWorkerClient(
            DiseaseInferenceGrpc.DiseaseInferenceBlockingStub blockingStub,
            @Value("${app.grpc.deadline-ms:15000}") long deadlineMs,
            @Value("${app.grpc.service-token:}") String serviceToken
    ) {
        this.blockingStub = blockingStub;
        this.deadlineMs = deadlineMs;
        this.serviceToken = serviceToken != null ? serviceToken.trim() : "";
    }

    @Override
    @CircuitBreaker(name = "aiWorkerGrpc", fallbackMethod = "analyzeImageFallback")
    @Retry(name = "aiWorkerGrpc")
    public InferenceOutcome analyzeImage(UUID imageId, String objectKey, String organType, String correlationId) {
        if (objectKey == null || objectKey.isBlank() || objectKey.contains("..") || objectKey.contains("://")) {
            throw new IllegalArgumentException("Refusing unsafe objectKey for gRPC inference");
        }

        ImageRequest request = ImageRequest.newBuilder()
                .setImageId(imageId.toString())
                .setObjectKey(objectKey)
                .setOrganType(organType != null ? organType : "LEAF")
                .setCorrelationId(correlationId != null ? correlationId : "")
                .build();

        DiseaseInferenceGrpc.DiseaseInferenceBlockingStub stub = blockingStub
                .withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS);
        if (!serviceToken.isEmpty()) {
            Metadata metadata = new Metadata();
            metadata.put(SERVICE_TOKEN_HEADER, serviceToken);
            stub = stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
        }

        DiagnosisResponse response = stub.analyzeImage(request);
        validateGrpcResponse(response);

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

    private void validateGrpcResponse(DiagnosisResponse response) {
        String status = response.getStatus();
        if (status == null || !ALLOWED_STATUSES.contains(status.toUpperCase())) {
            throw new IllegalArgumentException("Invalid gRPC diagnosis status: " + status);
        }
        if ("FAILED".equalsIgnoreCase(status)) {
            return;
        }
        float conf = response.getCalibratedConfidence();
        if (Float.isNaN(conf) || Float.isInfinite(conf) || conf < 0.0f || conf > 1.0f) {
            throw new IllegalArgumentException("Invalid calibrated confidence returned by worker: " + conf);
        }
        String primary = response.getPrimaryDisease();
        if (primary != null && !primary.isBlank() && !ALLOWED_DISEASE_CLASSES.contains(primary.toLowerCase())) {
            throw new IllegalArgumentException("Unrecognized primary disease class returned by worker: " + primary);
        }
        for (var det : response.getDetectionsList()) {
            if (!ALLOWED_DISEASE_CLASSES.contains(det.getDisease().toLowerCase())) {
                throw new IllegalArgumentException("Unrecognized detection disease class: " + det.getDisease());
            }
            if (!isUnitInterval(det.getConfidence()) || !isUnitInterval(det.getCalibratedConfidence())) {
                throw new IllegalArgumentException("Detection confidence out of [0, 1] bounds");
            }
            List<Float> box = det.getBoundingBoxList();
            if (!box.isEmpty()) {
                if (box.size() != 4) {
                    throw new IllegalArgumentException("Bounding box must contain exactly 4 coordinates");
                }
                for (Float coord : box) {
                    if (!isUnitInterval(coord)) {
                        throw new IllegalArgumentException("Bounding box coordinate out of [0, 1] bounds");
                    }
                }
                if (box.get(0) > box.get(2) || box.get(1) > box.get(3)) {
                    throw new IllegalArgumentException("Bounding box coordinates inverted (x1>x2 or y1>y2)");
                }
            }
        }
    }

    private boolean isUnitInterval(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value >= 0.0f && value <= 1.0f;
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
