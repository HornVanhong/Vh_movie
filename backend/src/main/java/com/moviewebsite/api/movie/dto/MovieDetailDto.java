package com.moviewebsite.api.movie.dto;

import java.util.List;

/** Detailed movie metadata including genres, top cast, and official YouTube videos. */
public record MovieDetailDto(
        long tmdbMovieId,
        String title,
        String tagline,
        String overview,
        String posterPath,
        String backdropPath,
        String releaseDate,
        Integer runtimeMinutes,
        Double voteAverage,
        Integer voteCount,
        List<GenreDto> genres,
        List<CastMemberDto> cast,
        List<VideoDto> videos
) {}
