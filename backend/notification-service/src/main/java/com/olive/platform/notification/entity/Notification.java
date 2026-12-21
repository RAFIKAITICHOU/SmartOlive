package com.olive.platform.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "recipient_id", nullable = false)
    private UUID recipientId;

    @Column(name = "event_id", nullable = false, unique = true, length = 128)
    private String eventId;

    @Column(name = "type", nullable = false, length = 64)
    private String type;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "message", nullable = false, length = 1000)
    private String message;

    @Column(name = "related_resource_id")
    private UUID relatedResourceId;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Notification() {
    }

    public Notification(UUID recipientId, String eventId, String type, String title, String message, UUID relatedResourceId) {
        this.id = UUID.randomUUID();
        this.recipientId = recipientId;
        this.eventId = eventId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.relatedResourceId = relatedResourceId;
        this.read = false;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.createdAt = Instant.now();
    }

    public void markAsRead() {
        this.read = true;
    }

    public UUID getId() { return id; }
    public UUID getRecipientId() { return recipientId; }
    public String getEventId() { return eventId; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public UUID getRelatedResourceId() { return relatedResourceId; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }
}
