package com.moviewebsite.api.audit.domain;

/** Administrative state changes recorded in {@code admin_audit_log} (FR-027). */
public enum AuditAction {
    ADMIN_BOOTSTRAPPED,
    USER_SUSPENDED,
    USER_REACTIVATED,
    REVIEW_HIDDEN,
    REVIEW_RESTORED,
    // SPEC-007 (FR-027 amended, PD-040): catalogue entry changes, target type MOVIE.
    MOVIE_CREATED,
    MOVIE_UPDATED,
    MOVIE_PUBLISHED,
    MOVIE_ARCHIVED,
    MOVIE_RESTORED,
    MOVIE_DELETED
}
