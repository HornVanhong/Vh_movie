package com.moviewebsite.api.movie.dto;

import java.util.List;

/** Movie summary returned in collections, search, and discover results. */
public record MovieSummaryDto(
        long tmdbMovieId,
        String title,
        String overview,
        String posterPath,
        String backdropPath,
        String releaseDate,
        Double voteAverage,
        List<Integer> genreIds
) {}
