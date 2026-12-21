package com.olive.platform.diagnosis.repository;

import com.olive.platform.diagnosis.entity.Diagnosis;
import com.olive.platform.diagnosis.entity.DiagnosisStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DiagnosisRepository extends JpaRepository<Diagnosis, UUID> {

    List<Diagnosis> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    Optional<Diagnosis> findByOwnerIdAndIdempotencyKey(UUID ownerId, String idempotencyKey);

    Optional<Diagnosis> findFirstByImageIdAndStatusInOrderByCreatedAtDesc(
            UUID imageId,
            Collection<DiagnosisStatus> statuses
    );
}
