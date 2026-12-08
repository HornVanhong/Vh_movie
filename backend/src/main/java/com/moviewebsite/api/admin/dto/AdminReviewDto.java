package com.moviewebsite.api.admin.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import com.moviewebsite.api.common.dto.MovieSource;
import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import java.time.Instant;
import java.util.UUID;

/**
 * Moderation view of a review (FR-022): no author email and no TMDB title. Reviews of catalogue
 * entries carry the entry's title and status, including archived entries (OQ-FRD-031).
 */
public record AdminReviewDto(
        UUID id,
        MovieSource movieSource,
        Long tmdbMovieId,
        UUID catalogueMovieId,
        String catalogueMovieTitle,
        CatalogueMovieStatus catalogueMovieStatus,
        UUID authorId,
        String authorDisplayName,
        int rating,
        String content,
        ReviewVisibility visibility,
        Instant hiddenAt,
        Instant createdAt,
        Instant updatedAt) {

    /** {@code entry} is the review's catalogue entry, or null for TMDB reviews. */
    public static AdminReviewDto from(ReviewEntity r, CatalogueMovieEntity entry) {
        return new AdminReviewDto(
                r.getId(), MovieSource.of(r.getTmdbMovieId()), r.getTmdbMovieId(), r.getCatalogueMovieId(),
                entry == null ? null : entry.getTitle(), entry == null ? null : entry.getStatus(),
                r.getUser().getId(), r.getUser().getDisplayName(),
                r.getRating(), r.getContent(), r.getVisibility(), r.getHiddenAt(),
                r.getCreatedAt(), r.getUpdatedAt());
    }
}
