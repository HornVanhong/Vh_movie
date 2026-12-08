package com.moviewebsite.api.audit.repository;

import com.moviewebsite.api.audit.domain.AdminAuditEntryEntity;
import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Append-only access to {@code admin_audit_log} (FR-027). Deliberately extends the bare
 * {@link Repository} marker (not {@code JpaRepository} or {@code JpaSpecificationExecutor}, which
 * both expose delete operations), so the code base has no way to update or delete entries.
 */
public interface AdminAuditRepository extends Repository<AdminAuditEntryEntity, UUID> {

    AdminAuditEntryEntity save(AdminAuditEntryEntity entry);

    long count();

    @Query(
            value = """
                    SELECT a FROM AdminAuditEntryEntity a
                     WHERE (:action IS NULL OR a.action = :action)
                       AND (:targetType IS NULL OR a.targetType = :targetType)
                       AND (:targetId IS NULL OR a.targetId = :targetId)
                       AND (:actorId IS NULL OR a.actorId = :actorId)
                     ORDER BY a.createdAt DESC, a.id
                    """,
            countQuery = """
                    SELECT COUNT(a) FROM AdminAuditEntryEntity a
                     WHERE (:action IS NULL OR a.action = :action)
                       AND (:targetType IS NULL OR a.targetType = :targetType)
                       AND (:targetId IS NULL OR a.targetId = :targetId)
                       AND (:actorId IS NULL OR a.actorId = :actorId)
                    """)
    Page<AdminAuditEntryEntity> search(
            @Param("action") AuditAction action,
            @Param("targetType") AuditTargetType targetType,
            @Param("targetId") UUID targetId,
            @Param("actorId") UUID actorId,
            Pageable pageable);
}
