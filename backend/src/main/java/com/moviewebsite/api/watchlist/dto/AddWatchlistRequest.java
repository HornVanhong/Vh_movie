package com.moviewebsite.api.watchlist.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Request payload for adding a TMDB movie to the signed-in user's watchlist. */
public record AddWatchlistRequest(
        @NotNull(message = "tmdbMovieId is required")
        @Positive(message = "tmdbMovieId must be positive")
        Long tmdbMovieId
) {}
