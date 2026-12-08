package com.moviewebsite.api.audit.dto;

import com.moviewebsite.api.audit.domain.AdminAuditEntryEntity;
import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read-only audit entry (FR-028); IDs only, {@code actorId} is null for the system actor. */
public record AuditEntryDto(
        UUID id,
        UUID actorId,
        AuditAction action,
        AuditTargetType targetType,
        UUID targetId,
        String reason,
        String beforeState,
        String afterState,
        List<String> changedFields,
        Instant createdAt) {

    public static AuditEntryDto from(AdminAuditEntryEntity e) {
        return new AuditEntryDto(
                e.getId(), e.getActorId(), e.getAction(), e.getTargetType(), e.getTargetId(),
                e.getReason(), e.getBeforeState(), e.getAfterState(),
                e.getChangedFields() == null ? List.of() : List.of(e.getChangedFields().split(",")),
                e.getCreatedAt());
    }
}
