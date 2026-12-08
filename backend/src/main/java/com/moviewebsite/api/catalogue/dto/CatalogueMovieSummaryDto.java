package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import java.time.LocalDate;
import java.util.UUID;

/** Card data for the homepage section and search block (FR-038, FR-039). */
public record CatalogueMovieSummaryDto(UUID id, String title, LocalDate releaseDate, String posterUrl) {

    public static CatalogueMovieSummaryDto from(CatalogueMovieEntity m, UUID posterImageId) {
        return new CatalogueMovieSummaryDto(m.getId(), m.getTitle(), m.getReleaseDate(), CatalogueImageUrls.of(posterImageId));
    }
}
