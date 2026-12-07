package com.moviewebsite.api.movie.client;

import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbGenreListResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbMovieDetailResponse;
import com.moviewebsite.api.movie.client.TmdbPayloads.TmdbPageResponse;
import com.moviewebsite.api.movie.dto.CollectionType;
import com.moviewebsite.api.movie.dto.DiscoverSortBy;

/** Server-side boundary for fetching movie metadata from TMDB. */
public interface TmdbClient {

    TmdbPageResponse fetchCollection(CollectionType type, int page);

    TmdbPageResponse searchMovies(String query, Integer year, int page);

    TmdbGenreListResponse fetchGenres();

    TmdbPageResponse discoverMovies(Integer genreId, Integer year, DiscoverSortBy sortBy, int page);

    TmdbMovieDetailResponse fetchMovieDetail(long tmdbMovieId);
}
