package com.moviewebsite.api.audit.service;

import com.moviewebsite.api.audit.domain.AdminAuditEntryEntity;
import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import com.moviewebsite.api.audit.dto.AuditEntryDto;
import com.moviewebsite.api.audit.repository.AdminAuditRepository;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.common.web.PageParams;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Writes and reads the append-only admin audit log (FR-027, FR-028). */
@Service
public class AuditLogService {

    private final AdminAuditRepository repository;

    public AuditLogService(AdminAuditRepository repository) {
        this.repository = repository;
    }

    /**
     * Records one entry inside the caller's transaction. {@code MANDATORY} makes a call outside a
     * transaction fail fast, so an admin change and its entry always commit or roll back together.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            UUID actorId,
            AuditAction action,
            AuditTargetType targetType,
            UUID targetId,
            String reason,
            String beforeState,
            String afterState) {
        record(actorId, action, targetType, targetId, reason, beforeState, afterState, null);
    }

    /**
     * As above, plus the names of changed fields for {@code MOVIE_UPDATED} (SPEC-007 §2.11). Only
     * names are stored, never values; {@code null} or empty means "not an update".
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            UUID actorId,
            AuditAction action,
            AuditTargetType targetType,
            UUID targetId,
            String reason,
            String beforeState,
            String afterState,
            List<String> changedFields) {
        String fields = changedFields == null || changedFields.isEmpty() ? null : String.join(",", changedFields);
        repository.save(new AdminAuditEntryEntity(
                UUID.randomUUID(), actorId, action, targetType, targetId,
                reason, beforeState, afterState, fields, Instant.now()));
    }

    @Transactional(readOnly = true)
    public PagedResponse<AuditEntryDto> search(
            AuditAction action, AuditTargetType targetType, UUID targetId, UUID actorId, int page, int size) {
        if (targetId != null && targetType == null) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "targetId requires targetType");
        }
        Page<AdminAuditEntryEntity> result =
                repository.search(action, targetType, targetId, actorId, PageParams.of(page, size));
        return new PagedResponse<>(
                result.getContent().stream().map(AuditEntryDto::from).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }
}
