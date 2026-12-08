package com.moviewebsite.api.admin.bootstrap;

import com.moviewebsite.api.audit.domain.AuditAction;
import com.moviewebsite.api.audit.domain.AuditTargetType;
import com.moviewebsite.api.audit.service.AuditLogService;
import com.moviewebsite.api.common.util.EmailNormalizer;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Promotes the account named by {@code ADMIN_BOOTSTRAP_EMAIL} to {@code ADMIN} (FR-017, SPEC-006 §2.8).
 * Never reads or stores a password. Idempotent: the conditional update writes at most one audit entry
 * even when several instances start at once.
 */
@Service
public class AdminBootstrapService {

    /** What the bootstrap did; the runner turns this into a log line without personal data. */
    public enum Outcome {
        NOT_CONFIGURED,
        NO_MATCHING_ACCOUNT,
        ACCOUNT_NOT_ACTIVE,
        ALREADY_ADMIN,
        PROMOTED
    }

    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AdminBootstrapService(UserRepository userRepository, AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Outcome bootstrap(String configuredEmail) {
        if (configuredEmail == null || configuredEmail.isBlank()) {
            return Outcome.NOT_CONFIGURED;
        }
        Optional<UserEntity> match = userRepository.findByEmail(EmailNormalizer.normalize(configuredEmail));
        if (match.isEmpty()) {
            return Outcome.NO_MATCHING_ACCOUNT;
        }
        UserEntity user = match.get();
        if (user.getStatus() != UserStatus.ACTIVE) {
            return Outcome.ACCOUNT_NOT_ACTIVE;
        }
        if (user.getRole() == UserRole.ADMIN) {
            return Outcome.ALREADY_ADMIN;
        }
        if (userRepository.promoteToAdminIfUser(user.getId(), Instant.now()) != 1) {
            return Outcome.ALREADY_ADMIN; // another instance won the race
        }
        auditLogService.record(
                null, AuditAction.ADMIN_BOOTSTRAPPED, AuditTargetType.USER, user.getId(),
                null, UserRole.USER.name(), UserRole.ADMIN.name());
        return Outcome.PROMOTED;
    }
}
