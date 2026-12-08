package com.moviewebsite.api.admin.service;

import com.moviewebsite.api.admin.dto.AdminUserDto;
import com.moviewebsite.api.admin.dto.UpdateUserStatusRequest;
import com.moviewebsite.api.admin.error.AdminConflictException;
import com.moviewebsite.api.admin.error.UserNotFoundException;
import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import com.moviewebsite.api.audit.service.AuditLogService;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.common.dto.PagedResponse;
import com.moviewebsite.api.common.util.LikePatterns;
import com.moviewebsite.api.common.web.PageParams;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin user search and status changes (FR-019, FR-020). */
@Service
public class AdminUserService {

    static final int MAX_QUERY_LENGTH = 100;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogService auditLogService;

    public AdminUserService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminUserDto> search(String q, UserStatus status, UserRole role, int page, int size) {
        String pattern = null;
        if (q != null && !q.isBlank()) {
            String trimmed = q.trim();
            if (trimmed.length() > MAX_QUERY_LENGTH) {
                throw new InvalidMovieRequestException(
                        "VALIDATION_ERROR", "q must not exceed " + MAX_QUERY_LENGTH + " characters");
            }
            pattern = LikePatterns.containsIgnoreCase(trimmed);
        }
        Page<UserEntity> result = userRepository.search(pattern, status, role, PageParams.of(page, size));
        return new PagedResponse<>(
                result.getContent().stream().map(AdminUserDto::from).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    /** SPEC-006 §2.4: validate, lock, check conflicts in order, apply, revoke, audit — one transaction. */
    @Transactional
    public AdminUserDto changeStatus(UUID actorId, UUID userId, UpdateUserStatusRequest request) {
        UserEntity target = userRepository.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
        if (target.getId().equals(actorId)) {
            throw new AdminConflictException("SELF_STATUS_CHANGE", "You cannot change your own account status");
        }
        if (target.getRole() == UserRole.ADMIN) {
            throw new AdminConflictException(
                    "ADMIN_TARGET_NOT_ALLOWED", "Administrator accounts cannot be changed in the portal");
        }
        UserStatus before = target.getStatus();
        if (before == request.status()) {
            throw new AdminConflictException("STATUS_UNCHANGED", "The account already has this status");
        }

        Instant now = Instant.now();
        target.setStatus(request.status());
        target.setUpdatedAt(now);
        if (request.status() == UserStatus.SUSPENDED) {
            refreshTokenRepository.revokeAllActiveForUser(userId, now);
        }
        auditLogService.record(
                actorId,
                request.status() == UserStatus.SUSPENDED ? AuditAction.USER_SUSPENDED : AuditAction.USER_REACTIVATED,
                AuditTargetType.USER,
                userId,
                request.reason(),
                before.name(),
                request.status().name());
        return AdminUserDto.from(target);
    }
}
