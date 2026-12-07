package com.moviewebsite.api.movie.dto;

/** Legitimate YouTube trailer or teaser metadata returned by TMDB. */
public record VideoDto(
        String id,
        String name,
        String site,
        String key,
        String type,
        boolean official
) {}
