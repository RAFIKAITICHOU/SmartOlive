package com.olive.platform.image.repository;

import com.olive.platform.image.entity.PlantImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface PlantImageRepository extends JpaRepository<PlantImage, UUID> {
}
