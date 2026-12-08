package com.moviewebsite.api.watchlist.dto;

import com.moviewebsite.api.common.dto.MovieSource;
import java.util.UUID;

/** Membership check payload for the detail-page watchlist toggle. */
public record WatchlistStatusDto(
        MovieSource movieSource,
        Long tmdbMovieId,
        UUID catalogueMovieId,
        boolean inWatchlist
) {

    public static WatchlistStatusDto tmdb(long tmdbMovieId, boolean inWatchlist) {
        return new WatchlistStatusDto(MovieSource.TMDB, tmdbMovieId, null, inWatchlist);
    }

    public static WatchlistStatusDto catalogue(UUID catalogueMovieId, boolean inWatchlist) {
        return new WatchlistStatusDto(MovieSource.CATALOGUE, null, catalogueMovieId, inWatchlist);
    }
}
