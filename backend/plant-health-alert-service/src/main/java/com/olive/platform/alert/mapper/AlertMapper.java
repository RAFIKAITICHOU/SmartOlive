package com.olive.platform.alert.mapper;

import com.olive.platform.alert.dto.AlertResponse;
import com.olive.platform.alert.entity.PlantHealthAlert;
import org.springframework.stereotype.Component;

@Component
public class AlertMapper {

    public AlertResponse toResponse(PlantHealthAlert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getReviewId(),
                alert.getDiagnosisId(),
                alert.getParcelId(),
                alert.getOwnerId(),
                alert.getDisease(),
                alert.getPriorityScore(),
                alert.getPriorityLevel(),
                alert.getSeverityLevel(),
                alert.getAffectedAreaPct(),
                alert.getConfidence(),
                alert.getAgronomistComment(),
                alert.getStatus(),
                alert.getAcknowledgedAt(),
                alert.getCreatedAt()
        );
    }
}
