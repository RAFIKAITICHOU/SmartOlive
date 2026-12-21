package com.olive.platform.image.repository;

import com.olive.platform.image.entity.PlantImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PlantImageRepository extends JpaRepository<PlantImage, UUID> {
    List<PlantImage> findByOwnerIdOrderByCapturedAtDesc(UUID ownerId);

    List<PlantImage> findByParcelIdOrderByCapturedAtDesc(UUID parcelId);
}
