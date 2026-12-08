package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueGenre;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieImageEntity;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Public view of a PUBLISHED entry (FR-037): no status, version, sizes or admin IDs. */
public record CatalogueMovieDto(
        UUID id,
        String title,
        String overview,
        LocalDate releaseDate,
        Integer runtimeMinutes,
        List<CatalogueGenre> genres,
        String trailerYoutubeKey,
        String posterUrl,
        String posterCredit,
        String backdropUrl,
        String backdropCredit,
        Instant publishedAt) {

    public static CatalogueMovieDto from(
            CatalogueMovieEntity m, CatalogueMovieImageEntity poster, CatalogueMovieImageEntity backdrop) {
        return new CatalogueMovieDto(
                m.getId(), m.getTitle(), m.getOverview(), m.getReleaseDate(), m.getRuntimeMinutes(),
                m.getGenresInOrder(), m.getTrailerYoutubeKey(),
                poster == null ? null : CatalogueImageUrls.of(poster.getId()),
                poster == null ? null : poster.getCredit(),
                backdrop == null ? null : CatalogueImageUrls.of(backdrop.getId()),
                backdrop == null ? null : backdrop.getCredit(),
                m.getPublishedAt());
    }
}
