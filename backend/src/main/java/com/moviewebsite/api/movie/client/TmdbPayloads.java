package com.moviewebsite.api.movie.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Internal TMDB JSON payload models isolated from public API DTOs. */
public final class TmdbPayloads {

    private TmdbPayloads() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbPageResponse(
            Integer page,
            List<TmdbMovieResult> results,
            @JsonProperty("total_pages") Integer totalPages,
            @JsonProperty("total_results") Long totalResults
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbMovieResult(
            Long id,
            String title,
            String overview,
            @JsonProperty("poster_path") String posterPath,
            @JsonProperty("backdrop_path") String backdropPath,
            @JsonProperty("release_date") String releaseDate,
            @JsonProperty("vote_average") Double voteAverage,
            @JsonProperty("genre_ids") List<Integer> genreIds
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbGenreListResponse(List<TmdbGenre> genres) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbGenre(Integer id, String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbMovieDetailResponse(
            Long id,
            String title,
            String tagline,
            String overview,
            @JsonProperty("poster_path") String posterPath,
            @JsonProperty("backdrop_path") String backdropPath,
            @JsonProperty("release_date") String releaseDate,
            Integer runtime,
            @JsonProperty("vote_average") Double voteAverage,
            @JsonProperty("vote_count") Integer voteCount,
            List<TmdbGenre> genres,
            TmdbCredits credits,
            TmdbVideos videos
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbCredits(List<TmdbCastMember> cast) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbCastMember(
            Long id,
            String name,
            String character,
            @JsonProperty("profile_path") String profilePath,
            Integer order
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbVideos(List<TmdbVideoResult> results) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TmdbVideoResult(
            String id,
            String name,
            String site,
            String key,
            String type,
            Boolean official
    ) {}
}
