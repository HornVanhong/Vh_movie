package com.moviewebsite.api.watchlist.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

/**
 * Add a movie to the signed-in user's watchlist: exactly one of a TMDB movie ID or a VH Movie
 * catalogue entry ID (FR-007 amended, FR-040).
 */
public record AddWatchlistRequest(
        @Positive(message = "tmdbMovieId must be positive")
        Long tmdbMovieId,
        UUID catalogueMovieId
) {

    @AssertTrue(message = "Provide exactly one of tmdbMovieId or catalogueMovieId")
    public boolean isExactlyOneMovieId() {
        return (tmdbMovieId == null) != (catalogueMovieId == null);
    }
}
