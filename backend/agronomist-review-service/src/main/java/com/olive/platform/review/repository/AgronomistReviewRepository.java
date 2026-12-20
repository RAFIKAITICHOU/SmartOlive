package com.olive.platform.review.repository;

import com.olive.platform.review.entity.AgronomistReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AgronomistReviewRepository extends JpaRepository<AgronomistReview, UUID> {
}
