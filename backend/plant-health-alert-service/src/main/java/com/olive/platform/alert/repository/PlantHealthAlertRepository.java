package com.olive.platform.alert.repository;

import com.olive.platform.alert.entity.PlantHealthAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PlantHealthAlertRepository extends JpaRepository<PlantHealthAlert, UUID> {
    boolean existsByReviewId(UUID reviewId);
    List<PlantHealthAlert> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
    List<PlantHealthAlert> findAllByOrderByCreatedAtDesc();
}
