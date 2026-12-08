package com.moviewebsite.api.common.dto;

/** Which ID space a movie reference belongs to (SPEC-007 §2.1). */
public enum MovieSource {
    TMDB,
    CATALOGUE;

    /** A row stores exactly one ID (V6); the TMDB ID being present decides the source. */
    public static MovieSource of(Long tmdbMovieId) {
        return tmdbMovieId != null ? TMDB : CATALOGUE;
    }
}
