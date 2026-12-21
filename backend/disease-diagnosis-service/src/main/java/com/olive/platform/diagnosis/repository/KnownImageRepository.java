package com.olive.platform.diagnosis.repository;

import com.olive.platform.diagnosis.entity.KnownImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface KnownImageRepository extends JpaRepository<KnownImage, UUID> {
}
