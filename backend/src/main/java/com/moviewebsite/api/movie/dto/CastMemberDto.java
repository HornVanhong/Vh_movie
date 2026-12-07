package com.moviewebsite.api.movie.dto;

/** Cast member summary for the movie detail page. */
public record CastMemberDto(
        long id,
        String name,
        String character,
        String profilePath
) {}
