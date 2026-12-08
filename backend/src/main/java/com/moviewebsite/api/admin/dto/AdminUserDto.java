package com.moviewebsite.api.admin.dto;

import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import java.time.Instant;
import java.util.UUID;

/** Safe admin view of an account (FR-019): never a password hash or token. */
public record AdminUserDto(
        UUID id, String email, String displayName, UserRole role, UserStatus status, Instant createdAt) {

    public static AdminUserDto from(UserEntity u) {
        return new AdminUserDto(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getStatus(), u.getCreatedAt());
    }
}
