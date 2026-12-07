package com.moviewebsite.api.watchlist.dto;

import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import java.time.Instant;
import java.util.UUID;

/** Safe API representation of a persisted watchlist movie entry. */
public record WatchlistItemDto(
        UUID id,
        long tmdbMovieId,
        String movieTitle,
        String posterPath,
        Integer releaseYear,
        Instant createdAt
) {
    public static WatchlistItemDto from(WatchlistItemEntity entity) {
        return new WatchlistItemDto(
                entity.getId(),
                entity.getTmdbMovieId(),
                entity.getMovieTitle(),
                entity.getPosterPath(),
                entity.getReleaseYearAsInteger(),
                entity.getCreatedAt());
    }
}
