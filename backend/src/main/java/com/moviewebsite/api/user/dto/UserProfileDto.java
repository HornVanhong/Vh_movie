package com.moviewebsite.api.user.dto;

import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import java.util.UUID;

/** Safe user profile DTO excluding password hashes and tokens. */
public record UserProfileDto(
        UUID id,
        String email,
        String displayName,
        UserRole role
) {
    public static UserProfileDto from(UserEntity entity) {
        return new UserProfileDto(
                entity.getId(),
                entity.getEmail(),
                entity.getDisplayName(),
                entity.getRole());
    }
}
