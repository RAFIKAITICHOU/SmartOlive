package com.olive.platform.dataset.repository;

import com.olive.platform.dataset.entity.AnnotatedSample;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AnnotatedSampleRepository extends JpaRepository<AnnotatedSample, UUID> {
    boolean existsByReviewId(UUID reviewId);
    List<AnnotatedSample> findAllByOrderByValidatedAtDesc();
    List<AnnotatedSample> findByCorrectedLabelIgnoreCaseOrderByValidatedAtDesc(String correctedLabel);
}
