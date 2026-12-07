package com.moviewebsite.api.watchlist.dto;

/** Membership check payload for detail-page watchlist toggle state. */
public record WatchlistStatusDto(
        long tmdbMovieId,
        boolean inWatchlist
) {}
