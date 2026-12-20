package com.olive.platform.image.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parcels")
public class Parcel {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "region", length = 100)
    private String region;

    @Column(name = "olive_variety", length = 100)
    private String oliveVariety;

    @Column(name = "area_hectares")
    private Double areaHectares;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Parcel() {
    }

    public Parcel(UUID ownerId, String name, String region, String oliveVariety, Double areaHectares) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.name = name;
        this.region = region;
        this.oliveVariety = oliveVariety;
        this.areaHectares = areaHectares;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getRegion() { return region; }
    public String getOliveVariety() { return oliveVariety; }
    public Double getAreaHectares() { return areaHectares; }
    public Instant getCreatedAt() { return createdAt; }
}
