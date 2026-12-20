package com.olive.platform.review.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agronomist_reviews")
public class AgronomistReview {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "diagnosis_id", nullable = false, unique = true)
    private UUID diagnosisId;

    @Column(name = "agronomist_id", nullable = false)
    private UUID agronomistId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 32)
    private ReviewDecision decision;

    @Column(name = "corrected_disease", length = 64)
    private String correctedDisease;

    @Column(name = "severity_level", length = 32)
    private String severityLevel;

    @Column(name = "affected_area_pct")
    private Double affectedAreaPct;

    @Column(name = "comment", length = 1000)
    private String comment;

    @Column(name = "reviewed_at", nullable = false, updatable = false)
    private Instant reviewedAt;

    protected AgronomistReview() {
    }

    public AgronomistReview(UUID diagnosisId, UUID agronomistId, ReviewDecision decision, String comment) {
        this.id = UUID.randomUUID();
        this.diagnosisId = diagnosisId;
        this.agronomistId = agronomistId;
        this.decision = decision;
        this.comment = comment;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.reviewedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getAgronomistId() { return agronomistId; }
    public ReviewDecision getDecision() { return decision; }
    public String getCorrectedDisease() { return correctedDisease; }
    public Instant getReviewedAt() { return reviewedAt; }
}
