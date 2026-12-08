package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Row of the admin catalogue list (FR-031). */
public record AdminMovieListItemDto(
        UUID id, String title, CatalogueMovieStatus status, LocalDate releaseDate, boolean hasPoster, Instant updatedAt) {

    public static AdminMovieListItemDto from(CatalogueMovieEntity m, boolean hasPoster) {
        return new AdminMovieListItemDto(
                m.getId(), m.getTitle(), m.getStatus(), m.getReleaseDate(), hasPoster, m.getUpdatedAt());
    }
}
