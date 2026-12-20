package com.olive.platform.alert.repository;

import com.olive.platform.alert.entity.PlantHealthAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface PlantHealthAlertRepository extends JpaRepository<PlantHealthAlert, UUID> {
}
