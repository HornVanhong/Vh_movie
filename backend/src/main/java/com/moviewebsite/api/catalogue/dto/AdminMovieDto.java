package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueGenre;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieImageEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Full admin view of a catalogue entry (FR-030–FR-036). */
public record AdminMovieDto(
        UUID id,
        String title,
        String overview,
        LocalDate releaseDate,
        Integer runtimeMinutes,
        List<CatalogueGenre> genres,
        String trailerYoutubeKey,
        CatalogueMovieStatus status,
        long version,
        Instant firstPublishedAt,
        Instant publishedAt,
        AdminMovieImageDto poster,
        AdminMovieImageDto backdrop,
        Instant createdAt,
        Instant updatedAt) {

    public static AdminMovieDto from(
            CatalogueMovieEntity m, CatalogueMovieImageEntity poster, CatalogueMovieImageEntity backdrop) {
        return new AdminMovieDto(
                m.getId(), m.getTitle(), m.getOverview(), m.getReleaseDate(), m.getRuntimeMinutes(),
                m.getGenresInOrder(), m.getTrailerYoutubeKey(), m.getStatus(), m.getVersion(),
                m.getFirstPublishedAt(), m.getPublishedAt(),
                AdminMovieImageDto.from(poster), AdminMovieImageDto.from(backdrop),
                m.getCreatedAt(), m.getUpdatedAt());
    }
}
