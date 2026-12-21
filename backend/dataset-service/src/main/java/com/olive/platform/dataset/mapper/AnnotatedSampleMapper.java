package com.olive.platform.dataset.mapper;

import com.olive.platform.dataset.dto.AnnotatedSampleResponse;
import com.olive.platform.dataset.entity.AnnotatedSample;
import org.springframework.stereotype.Component;

@Component
public class AnnotatedSampleMapper {

    public AnnotatedSampleResponse toResponse(AnnotatedSample sample) {
        return new AnnotatedSampleResponse(
                sample.getId(),
                sample.getImageId(),
                sample.getDiagnosisId(),
                sample.getReviewId(),
                sample.getAgronomistId(),
                sample.getOriginalPrediction(),
                sample.getCorrectedLabel(),
                sample.getModelVersion(),
                sample.getValidatedAt()
        );
    }
}
