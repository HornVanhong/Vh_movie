package com.moviewebsite.api.user.domain;

/** Projection of the stored role and status used to authorize each request (FR-021, SPEC-006 §2.1). */
public interface UserAuthState {
    UserRole getRole();

    UserStatus getStatus();
}
