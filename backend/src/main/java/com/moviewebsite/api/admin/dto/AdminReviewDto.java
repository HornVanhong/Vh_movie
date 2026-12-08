package com.moviewebsite.api.admin.dto;

import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import java.time.Instant;
import java.util.UUID;

/** Moderation view of a review (FR-022): no author email and no TMDB title. */
public record AdminReviewDto(
        UUID id,
        long tmdbMovieId,
        UUID authorId,
        String authorDisplayName,
        int rating,
        String content,
        ReviewVisibility visibility,
        Instant hiddenAt,
        Instant createdAt,
        Instant updatedAt) {

    public static AdminReviewDto from(ReviewEntity r) {
        return new AdminReviewDto(
                r.getId(), r.getTmdbMovieId(), r.getUser().getId(), r.getUser().getDisplayName(),
                r.getRating(), r.getContent(), r.getVisibility(), r.getHiddenAt(),
                r.getCreatedAt(), r.getUpdatedAt());
    }
}
