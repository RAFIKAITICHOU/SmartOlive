package com.olive.platform.diagnosis.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.diagnosis.dto.DetectionDto;
import com.olive.platform.diagnosis.dto.DiagnosisResponse;
import com.olive.platform.diagnosis.entity.Diagnosis;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class DiagnosisMapper {

    private static final TypeReference<List<DetectionDto>> DETECTION_LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    public DiagnosisMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public DiagnosisResponse toResponse(Diagnosis diagnosis) {
        return new DiagnosisResponse(
                diagnosis.getId(),
                diagnosis.getImageId(),
                diagnosis.getParcelId(),
                diagnosis.getOwnerId(),
                diagnosis.getStatus(),
                diagnosis.getPrimaryDisease(),
                diagnosis.getCalibratedConfidence(),
                diagnosis.isCalibrated(),
                deserializeDetections(diagnosis.getDetectionsJson()),
                diagnosis.getModelVersion(),
                diagnosis.getAbstentionReason(),
                diagnosis.getErrorMessage(),
                diagnosis.getProvisionalWarning(),
                diagnosis.getInferenceTimeMs(),
                diagnosis.getCorrelationId(),
                diagnosis.getCreatedAt(),
                diagnosis.getUpdatedAt()
        );
    }

    public String serializeDetections(List<DetectionDto> detections) {
        try {
            return objectMapper.writeValueAsString(detections != null ? detections : Collections.emptyList());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize detections", ex);
        }
    }

    public List<DetectionDto> deserializeDetections(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, DETECTION_LIST_TYPE);
        } catch (JsonProcessingException ex) {
            return Collections.emptyList();
        }
    }
}
