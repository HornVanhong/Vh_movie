package com.moviewebsite.api.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Append-only audit entry (Flyway V5, FR-027). Immutable: no setters, every column
 * {@code updatable = false}, and Hibernate never issues UPDATEs for it. Holds IDs only, no PII.
 */
@Entity
@Immutable
@Table(name = "admin_audit_log")
public class AdminAuditEntryEntity {

    @Id
    @Column(updatable = false)
    private UUID id;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20, updatable = false)
    private AuditTargetType targetType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;

    @Column(length = 500, updatable = false)
    private String reason;

    @Column(name = "before_state", length = 20, updatable = false)
    private String beforeState;

    @Column(name = "after_state", length = 20, updatable = false)
    private String afterState;

    /** Comma-separated field names for {@code MOVIE_UPDATED} only; never field values (V6, PD-040). */
    @Column(name = "changed_fields", length = 200, updatable = false)
    private String changedFields;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AdminAuditEntryEntity() {}

    public AdminAuditEntryEntity(
            UUID id,
            UUID actorId,
            AuditAction action,
            AuditTargetType targetType,
            UUID targetId,
            String reason,
            String beforeState,
            String afterState,
            String changedFields,
            Instant createdAt) {
        this.id = id;
        this.actorId = actorId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reason = reason;
        this.beforeState = beforeState;
        this.afterState = afterState;
        this.changedFields = changedFields;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActorId() {
        return actorId;
    }

    public AuditAction getAction() {
        return action;
    }

    public AuditTargetType getTargetType() {
        return targetType;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public String getReason() {
        return reason;
    }

    public String getBeforeState() {
        return beforeState;
    }

    public String getAfterState() {
        return afterState;
    }

    public String getChangedFields() {
        return changedFields;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
