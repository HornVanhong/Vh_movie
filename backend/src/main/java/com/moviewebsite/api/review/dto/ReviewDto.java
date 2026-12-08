package com.moviewebsite.api.review.dto;

import com.moviewebsite.api.common.dto.MovieSource;
import com.moviewebsite.api.review.domain.ReviewEntity;
import java.time.Instant;
import java.util.UUID;

/**
 * Public review summary DTO; never exposes author email, password hash, or internal user ID.
 * {@code hiddenByModerator} can only be true on the viewer's own review (FR-026); the moderation
 * reason is never included (OQ-FRD-019).
 */
public record ReviewDto(
        UUID id,
        MovieSource movieSource,
        Long tmdbMovieId,
        UUID catalogueMovieId,
        String authorDisplayName,
        int rating,
        String content,
        Instant createdAt,
        Instant updatedAt,
        boolean isOwner,
        boolean hiddenByModerator
) {
    public static ReviewDto from(ReviewEntity entity, UUID currentUserId) {
        boolean owner = currentUserId != null && entity.getUser().getId().equals(currentUserId);
        return new ReviewDto(
                entity.getId(),
                MovieSource.of(entity.getTmdbMovieId()),
                entity.getTmdbMovieId(),
                entity.getCatalogueMovieId(),
                entity.getUser().getDisplayName(),
                entity.getRating(),
                entity.getContent(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                owner,
                entity.isHidden());
    }
}
