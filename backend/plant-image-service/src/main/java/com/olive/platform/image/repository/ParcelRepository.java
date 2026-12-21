package com.olive.platform.image.repository;

import com.olive.platform.image.entity.Parcel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ParcelRepository extends JpaRepository<Parcel, UUID> {
    List<Parcel> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
}
