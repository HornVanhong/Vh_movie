package com.moviewebsite.api.watchlist.dto;

import com.moviewebsite.api.catalogue.dto.CatalogueMovieSummaryDto;
import com.moviewebsite.api.common.dto.MovieSource;
import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import java.time.Instant;
import java.util.UUID;

/**
 * Safe API representation of a watchlist entry. TMDB rows show their stored snapshot; catalogue rows
 * show the entry's current title, year and poster (SPEC-007 §2.8).
 */
public record WatchlistItemDto(
        UUID id,
        MovieSource movieSource,
        Long tmdbMovieId,
        UUID catalogueMovieId,
        String movieTitle,
        String posterPath,
        String posterUrl,
        Integer releaseYear,
        Instant createdAt
) {

    public static WatchlistItemDto from(WatchlistItemEntity entity) {
        return new WatchlistItemDto(
                entity.getId(), MovieSource.TMDB, entity.getTmdbMovieId(), null,
                entity.getMovieTitle(), entity.getPosterPath(), null,
                entity.getReleaseYearAsInteger(), entity.getCreatedAt());
    }

    public static WatchlistItemDto from(WatchlistItemEntity entity, CatalogueMovieSummaryDto movie) {
        return new WatchlistItemDto(
                entity.getId(), MovieSource.CATALOGUE, null, entity.getCatalogueMovieId(),
                movie.title(), null, movie.posterUrl(),
                movie.releaseDate() == null ? null : movie.releaseDate().getYear(),
                entity.getCreatedAt());
    }
}
