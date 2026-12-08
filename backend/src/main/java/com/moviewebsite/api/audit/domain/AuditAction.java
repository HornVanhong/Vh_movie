package com.moviewebsite.api.audit.domain;

/** Administrative state changes recorded in {@code admin_audit_log} (FR-027). */
public enum AuditAction {
    ADMIN_BOOTSTRAPPED,
    USER_SUSPENDED,
    USER_REACTIVATED,
    REVIEW_HIDDEN,
    REVIEW_RESTORED
}
