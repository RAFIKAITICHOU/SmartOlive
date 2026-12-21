package com.olive.platform.review.mapper;

import com.olive.platform.review.dto.ReviewQueueItemResponse;
import com.olive.platform.review.dto.ReviewResponse;
import com.olive.platform.review.entity.AgronomistReview;
import com.olive.platform.review.entity.ReviewQueueItem;
import org.springframework.stereotype.Component;

@Component
public class ReviewMapper {

    public ReviewResponse toResponse(AgronomistReview review) {
        return new ReviewResponse(
                review.getId(),
                review.getDiagnosisId(),
                review.getImageId(),
                review.getParcelId(),
                review.getOwnerId(),
                review.getAgronomistId(),
                review.getDecision(),
                review.getOriginalPrediction(),
                review.getCorrectedDisease(),
                review.getCalibratedConfidence(),
                review.getModelVersion(),
                review.getSeverityLevel(),
                review.getAffectedAreaPct(),
                review.getComment(),
                review.getReviewedAt()
        );
    }

    public ReviewQueueItemResponse toQueueResponse(ReviewQueueItem item) {
        boolean uncertain = "ABSTAINED".equalsIgnoreCase(item.getDiagnosisStatus())
                || (item.getCalibratedConfidence() != null && item.getCalibratedConfidence() < 0.55);
        return new ReviewQueueItemResponse(
                item.getDiagnosisId(),
                item.getImageId(),
                item.getParcelId(),
                item.getOwnerId(),
                item.getDiagnosisStatus(),
                item.getPrimaryDisease(),
                item.getCalibratedConfidence(),
                item.getModelVersion(),
                item.getQueueStatus(),
                uncertain,
                item.getCreatedAt()
        );
    }
}
