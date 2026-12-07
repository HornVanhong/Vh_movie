package com.moviewebsite.api.auth.security;

import com.moviewebsite.api.user.domain.UserRole;
import java.util.UUID;

/** Authenticated principal stored in the Spring Security context from validated JWT access tokens. */
public record AuthenticatedUser(UUID userId, UserRole role) {}
